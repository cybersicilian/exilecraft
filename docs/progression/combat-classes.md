# Combat classes, act by act

A pass over how the pack fights, 2026-11-29. It groups the Fight skills into four macro-archetypes, Terraria's four
classes under our rules, and gives each one something at every act from 0 to 11. Ian reviewed every item the same day
(#540): all kept except the Hide drum, with the mace and quarterstaff added. The skills are the 30-skill layout in
[skills-30.md](skills-30.md), which came out of the same review.
It reads the skills tab ([04-skills-and-perks.md](../handoff/design-doc/04-skills-and-perks.md)), the Calamity and
Thorium section ([03-celestech-evaluation.md](../handoff/design-doc/02-whats-in-the-pack/03-celestech-evaluation.md)),
the Magic tab ([07-magic.txt](../handoff/design-doc/07-magic.txt)), [magic-by-act.md](magic-by-act.md), the gear
family ([families/gear.md](families/gear.md)), the guns family (branch `claude/gunsmithing`),
[material-roles.md](material-roles.md), [ammo-and-turrets.md](../ammo-and-turrets.md) and the boss ladder. Magic's
spell content belongs to [spellcraft.md](spellcraft.md) (#528) and isn't repeated here.

## The four archetypes

**An archetype is how you fight: your range and where your damage comes from. A skill is what you hold.** There's no
class pick: you are the archetype whose weapons you use, and a player can mix them. Each archetype owns two Fight
skills, and two more (Throwing and Siegecraft) are shared by all. Each archetype has one **group role**, so a group of
four covers each other.

| Archetype | Damage from | Skills it trains | Group role (skill or branch) | What the group role does |
| --- | --- | --- | --- | --- |
| Melee | Swords, axes, maces, hammers, quarterstaves, spears in hand | Warrior | Sentinel (skill) | Holds attention and takes the hits |
| Ranged | Bows, crossbows, slings, guns | Archery, Gunnery | Trapper (Archery branch) | Marks, slows and grounds targets for everyone |
| Magic | Foci and tomes | Channeling | Healer (Warding, a skill) | Mends and shields allies' limbs |
| Summoning | Constructs, sentries, whips | Summoning | Bard (Performance, a skill) | Songs that help everyone in earshot |
| Shared | Thrown blades and spears (the Rogue); cannons, turrets, charges | Throwing, Siegecraft | none | Any class can throw or crew a gun |

The Rogue is the Throwing skill's Rogue branch, open to every class (its Stealth meter and stealth strike, #185).
The Trapper is the one group role that is a branch, not a skill.

## Rules this ladder follows

- **Verbs, not numbers.** Each act's item is something new to do. Damage keeps pace through the act's material and
  the skill's flat bonus, never through a "stronger copy".
- **Gear is Tinkers.** Every weapon, focus, whip, instrument and shield here is a Tinkers build or part.
  No boss drops a finished weapon.
- **One trophy part per boss, for one archetype.** Each ladder boss already drops a trophy part (the bosses' first
  wave, gear hook 3). This pass gives each one to an archetype, so trophies rotate through the four (table below).
- **Each material keeps one verb.** New verbs here go to materials marked open in material-roles.md. They never
  give a second verb to a material that already has one.
- **Perks stay perks.** No item repeats a perk, a move or a feat. Each new row was checked against the skills tab.

Key: ✓ built, ◇ designed elsewhere (named source), ✚ new in this pass.

## The ladder

| Act | Melee (and Sentinel) | Ranged (and Trapper, Rogue) | Magic (and Healer) | Summoning (and Bard) |
| --- | --- | --- | --- | --- |
| 0 Landfall | ◇ Knapped flint dagger, sword, hand axe; ✚ **Quarterstaff**; Better Combat swing patterns. Sentinel: ◇ travelers' shield | ✚ **Sling**; ◇ shuriken, javelin (Throwing); ✓ arrow rack | none, by design (Hedge mage: three lightning scrolls, magic-by-act 7) | none (summon spells train Summoning, magic-by-act 6) |
| 1 Tolling Ring | ◇ heavy tools (broad axe, cleaver, scythe, sledge, battlesign); ✚ **Mace**; ✓ hammer smash; ✓ Bellbronze rings; trophy ◇ Tolling hammer head. Sentinel: ◇ plate armour and shield | ◇ longbow; ◇ flintlock and arquebus (guns); ✚ **Throwing knife** (Rogue); ✚ **Fletcher's satchel**; ✓ arrow turret | ◇ Spark wand, Gale staff; ◇ Grounding band; ✓ scrolls | ◇ Clockwork finch; ✚ **Rawhide lash** (first whip); ✚ **Brass horn** (Bard) |
| 2 Splinter Matriarch | ◇ silver (undead bane), lead (knockback heads); ✚ **Weighted pommel**. Sentinel: ◇ Shardglass armour | ◇ crossbow; ◇ lead-cored guns; ✚ **Chakram** (Rogue); ✚ **Knife bandolier** (Rogue) | ◇ Frost needle, Rainleaf staff, Field tome, Focus lens. Healer: ◇ Starmoss wand (moved here, magic-by-act 3) | ◇ Brass hound; trophy ✚ **Brood core** |
| 3 Mossback Engine | ◇ war pick, swasher; ◇ verdigris regrows in sunlight. Sentinel: trophy ✚ **Mossback boss**; ✚ **Challenge gorget** | ✓ **Amethyst broadhead**; ◇ clockwork rifle; ◇ CBC fire control (base) | ◇ Stormwire rod, Quarry staff; ◇ Siphon locket, Resonance coil | ◇ Lantern wisps; ◇ Spark post sentry (act set here) |
| 4 Foundry Keeper | ◇ steel: quench, temper and fold (forging step); ◇ Scorchsteel. Sentinel: ✓ **Obsidian-faced shield**; ◇ slimesuit | trophy ✚ **Keeper's mould** (Rogue); ◇ Create: Gunsmithing guns | ◇ Cinder wand, Ember brazier | ◇ Ember imp; ◇ Conductor's baton; ◇ Frost spire sentry (act set here); ✚ **Lute** (Bard) |
| 5 Overworld bosses | ◇ cobalt, manyullyn, knightmetal; ◇ Cinderite (cuts Foundry stone); trophy ✚ **Slag maw**; ◇ Mowzie's Earthrend modifier (design call 2). Sentinel: ◇ hepatizon | trophy ✚ **Gale limb** | ◇ Grave lantern, Grimoire, Spellguard charm; ◇ Mowzie's Sol Visage and ice crystal modifiers (design call 2); ◇ Neo Vitae | ◇ Grave moth swarm; ◇ Grave bell sentry (act set here) |
| 6 The Warden | ✓ **Hushed** (echo shard modifier) | ✚ **Lure arrow** (Trapper) | ◇ Lodestone staff, Mirror pendant | ◇ Stormwire drones; trophy ✚ **Sculk tine** (Bard) |
| 7 The Wither | ◇ Starsteel spends Resonance; ✚ **Flail** | ✚ **Repeater**; ✓ **Wireless resupply** | ◇ legendary ink, Starcharm; trophy ✚ **Starheart focus** (Healer) | ◇ Stone warden (it taunts: Summoning's guard); ◇ Storm coil sentry (act set here) |
| 8 Ender Dragon | ✚ **Displace** (Enderite trait), on a lunge | ✚ **Displace** on an arrow | ◇ Void staff, Codex | trophy ✚ **Perch crystal** (sentry) |
| 9 Second wave | trophy ✚ **Abbot's bore**. Sentinel: trophy ✚ **Loomed pavise** | trophy ✚ **Walker's breech** | ◇ mana implants (magic-by-act 8) | ◇ Starling |
| 10 The four Reaches | ◇ Tensium (a stored strike). Sentinel: trophy ✚ **Escapement plate** | ◇ Fulgurium (energy weapons); trophy ✚ **Tyrant's coil** | ◇ Reach foci, Hollow seal. Healer: trophy ✚ **Choir prism** | trophy ✚ **Wyrm core** |
| 10 Dark Realm, Afterlight | ✚ **Starforge transfer** (all four, below) | same | trophy ✚ **Echo focus** (the Echoes) | same |

Magic gets the fewest trophies because it already gets a new focus at nearly every act from crafting.

## The new items

Each row says what system it plugs into. None adds a screen, a meter or a Ledger page.

### Melee and Sentinel

| Item | Act | Kind | What you can do | Plugs into |
| --- | --- | --- | --- | --- |
| Quarterstaff | 0 | Exile Tinkers tool (two shod ends, a haft) | Fast double strikes and a parry; trains Warrior's Blunt branch, never Channeling (it has no focus) | Better Combat swings; the first blunt weapon besides the stone sledge |
| Mace | 1 | Exile Tinkers tool (flanged head, haft) | Dents the armour piece it hits, so later hits on that piece land harder; one-handed, with a shield | Better Combat's mace swing; the vanilla mace is cut to the hammer |
| Weighted pommel | 2 | Accessory (lead) | A sneaking attack is a pommel strike that breaks a foe's cast or charge-up | Curios pool; lead's role is mass |
| Challenge gorget | 3 | Accessory (bronze) | A hit you block turns the attacker onto you for a few seconds: the Sentinel's taunt | Curios pool; mob targeting |
| Mossback boss | 3 | Trophy shield part | A block vents steam: foes in front are scalded and lose sight of you | Tinkers shield; Mossback Engine's steam phase |
| Obsidian-faced shield | 4 | Shield plating (obsidian) | A raised shield stops explosions and their knockback | Obsidian's blast-proof role, carried onto a shield |
| Slag maw | 5 | Trophy axe or cleaver head | Hits coat a foe in slag. The third hit hardens it in place for a moment | Slag Regent (#181) |
| Hushed | 6 | Trait (echo shard) | Kills and footsteps make no vibration: sculk, the Warden and listeners don't hear them | Gives Act 6 a gear verb (finding 1); on armour too, so the trait is one verb |
| Flail | 7 | Exile Tinkers tool (ball, chain, haft) | Hold use to whirl it round you: each turn of the chain strikes every foe within 3 blocks, harder each turn up to a full blow; you walk slowly while it whirls | Better Combat's mace swing for the plain hit; `classtools/WhirlingModifier` (#2488) |
| Displace | 8 | Trait (Enderite) | On a melee lunge you end up behind the target; on an arrow, the target is pulled toward you | Closes Enderite's open verb (material-roles C9) |
| Harrier's talon | 9 | Trophy scythe blade | Verb to set (the old Abbot's bore went with the old trio, #563) | Iron Harrier |
| Sapper's jaw | 9 | Trophy pickaxe head | Verb to set (the old Loomed pavise went with the old trio, #563) | Sapper Leviathan |
| Escapement plate | 10 | Trophy chest plating | Once a fight, after a heavy hit, your clock runs back three seconds: health and place | The Escapement (the Gearward) |

### Ranged, Trapper and Throwing

| Item | Act | Kind | What you can do | Plugs into |
| --- | --- | --- | --- | --- |
| Sling | 0 | Exile Tinkers tool (pouch, cord) | Throws stones from your ammo slot; Archery trains from day one | Ammo slots (#460); the arrow rack |
| Throwing knife | 1 | Exile Tinkers tool (blade, grip) | The Rogue's throw, trained by Throwing; its Rogue branch brings it back to your hand | #185; head material adds the stealth-strike effect |
| Fletcher's satchel | 1 | Accessory (hide) | Arrows stuck in foes or blocks come back to you as you walk past | Curios pool; ammo slots |
| Chakram | 2 | Exile Tinkers tool (ring blade, grip) | A ring blade that flies out and back, cutting on both passes | #185 |
| Knife bandolier | 2 | Accessory (leather) | Throwing knives ride the ammo slot and throw with the use key, whatever you hold | Ammo slots; the Rogue's accessory family (finding 2) |
| Amethyst broadhead | 3 | Arrow and thrown head (amethyst bronze) | Leaves crystal shards in a foe; your next hit on it bursts them | Closes amethyst bronze's open verb (C9) |
| Keeper's mould | 4 | Trophy thrown head | A thrown blade sheds a molten copy that strikes a beat later and leaves a slowing puddle | Foundry Keeper's phase two, which throws copies of your tool |
| Gale limb | 5 | Trophy bow limb | A shot loosed in mid-air throws you the other way on a gust | Gale Orrery (#181); its Gimbal still gives the wings |
| Lure arrow | 6 | Arrow fitting (sculk sensor) | Where it lands it sounds like footsteps; sculk and blind mobs go there | Trapper; the Deep Dark's sound rules |
| Repeater | 7 | Exile Tinkers tool (limb, grip, string: the crossbow's parts) | One slow draw loads a bolt and a magazine of four more; each shot racks the next from your ammo at once, until the magazine is spent | Tinkers' crossbow and ammo hooks; `classtools/RepeaterItem` (#2488) |
| Wireless resupply | 7 | Core rule | With an AE2 wireless terminal carried or worn and an access point in reach, empty ammo slots refill from your network | `AmmoRefill`; AE2 opens at Act 7; built: `compat/ae2/WirelessResupply` |
| Wrecking ball | 9 | Trophy sledge-hammer head | Verb to set (the old Walker's breech went with the old trio, #563) | Crane Foreman; gun plans |
| Tyrant's coil | 10 | Trophy gun lock | A gun charged under lightning or at a Stormwire spire fires a beam that jumps along metal | Arc Tyrant (the Stormwire) |

#### Aim

Ian, 2026-12-06: ranged weapons are harder to aim until their skill is levelled, after Abiotic Factor. Each arrow, thrown weapon or gun round strays off the aimed line, in a random direction, as it leaves. The stray is drawn from a normal spread whose width follows the shooter's Archery, Throwing or Gunnery level. It starts at 6 degrees at level 1, falls along a square curve (fast at first), and reaches nothing at level 60. No stray goes past 2.5 spreads, and the weapon's own spread still applies on top. The rule is `exile.rules.AimSpread`, tested by `AimSpreadTest`; the game side is `combat/RangedAim`, which reads the shot's skill with `CombatEvents.shotSkill`. The crosshair shows the same room (#2473, `combat/client/AimSway`). While a ranged weapon is readied, four ticks stand round it at the spread's width on screen and drift on a slow wobble; they close up as the skill rises. The client learns the three levels from `combat/AimSync`.

### Magic and Healer

The foci, tomes and accessories are the Magic tab's, with magic-by-act's fixes. This pass adds three trophy parts:

| Item | Act | Kind | What you can do | Plugs into |
| --- | --- | --- | --- | --- |
| Starheart focus | 7 | Trophy focus crystal | A healing cast turns the ally's harmful effects (wither, poison, bleeding) into regeneration | The Wither; the holy school |
| Choir prism | 10 | Trophy focus crystal | A healing cast splits across every ally its light reaches | Prism Choir (the Prism) |
| Echo focus | 11 | Trophy focus crystal | Your echo casts the same spell again a beat later | The Echoes (Afterlight) |

### Summoning and Bard

Constructs are the Magic tab's, built with Modular Golems (metal, humanoid and dog golems from parts, each metal its own
trait; #629). This pass gives whips and the four sentries their acts and adds the Bard's
instruments, which train Performance. The two instruments have two song shapes, calls and held songs, so each is
its own verb:

| Item | Act | Kind | What you can do | Plugs into |
| --- | --- | --- | --- | --- |
| Rawhide lash | 1 | Exile Tinkers whip (lash, handle, binding) | The first whip: its crack tags a foe for your constructs; later lashes take later materials' traits | Magic tab whips, which had no act |
| Brass horn | 1 | Exile Tinkers instrument (bell, reed) | Calls: one blast spends Inspiration on an instant effect (a rally, a guard stance) | Brass's role is instruments |
| Brood core | 2 | Trophy construct core | A construct that breaks into three shardlings instead of being lost | Splinter Matriarch's phase two |
| Lute | 4 | Exile Tinkers instrument (body, steel strings) | Held songs: the effect lasts while you keep playing | Steel is the first metal drawn to wire |
| Sculk tine | 6 | Trophy instrument part | A song's last note sends a sonic boom along the line you face | The Warden |

Immersive Melodies (in the pack since 2026-11-29) is a pastime: its eleven instruments play songs and train
Musicianship (#1000), with no Bard effect. The Bard's calls and songs are the Exile Tinkers Brass horn and Lute (#542);
its trumpet and lute stood in for them until those were built (#576).
| Perch crystal | 8 | Trophy sentry | Its beam mends your constructs | The Ender Dragon's healing crystals |
| Wyrm core | 10 | Trophy construct core | A construct that swims through stone and surfaces under foes | Crucible Wyrm (the Kiln) |

Sentry acts (Summoning 70 still needed to place one): Spark post 3 (electricity), Frost spire 4 (the first grown
ice crystal), Grave bell 5 (blood), Storm coil 7 (Oritech power).

### After the Hollow Star (Act 10, Afterlight): the Starforge transfer

The Archon's Starforge is the top Tinkers tier: set the Archon's **Starforge Plate** on a gunsmith's vise to make it
the Starforge, set the three **Echo Cores** in it (one from each Echo; Ian, 2026-12-13, #3485), and spend one
**Echo Glass** (from the Echoes) per transfer. Its verb: lift (copy) one trophy part's
modifier onto any tool of another archetype as a free upgrade, once per tool (marked `exile_tinkers:starforged`; the
trophy part keeps its own verb). A Sentinel can carry the Gale limb's gust on a shield, or a Bard the Slag maw's slag
on a lash. It is the ladder's one hybrid step.

**Built (#2987, uncompiled):** `trophy/StarforgeTransfer` (`exile_tinkers:starforge_plate`, `exile_tinkers:echo_glass`,
vise upgrade on `vise/ViseBlockEntity`, item tags `#exile_tinkers:archetype/*`, modifier tags
`tinkering/tags/modifiers/trophy/*`), tested by `trophy/StarforgeGameTest`.

**Lineage, the Starforge's second verb (#1175, 2026-12-13, uncompiled).** A tool built with trophy parts from three or
more rungs can be woken: clamp it in the Starforge, lay an Echo Glass on it and strike. From then on each hand-to-hand
blow it lands is followed by an echo of the blow on the same foe, and since the echo is the tool's own strike, every
trophy part's verb fires again in it. The keepers answer in turn, oldest rung first: the first echo lands half a blow,
each after it three quarters of the one before (never under a fifth), then the round starts again. No new item; the
mark is `exile_tinkers:lineage` in the tool's data. Rules `combat/Lineage`, mod `trophy/LineageTool`.

## Trophy parts by boss

| Rung | Boss | Archetype | Trophy part |
| --- | --- | --- | --- |
| 1 | The Tolling Ring | Melee | Tolling hammer head (designed) |
| 2 | The Splinter Matriarch | Summoning | Brood core |
| 3 | The Mossback Engine | Sentinel | Mossback boss |
| 4 | The Foundry Keeper | Ranged (Rogue) | Keeper's mould |
| 5 | The Slag Regent | Melee | Slag maw |
| 5 | The Gale Orrery | Ranged | Gale limb |
| 5 | Mowzie's bosses | Melee, Magic | Their cut gear as modifiers (design call 2) |
| 6 | The Warden | Bard; Melee | Sculk tine; Tendril Guard (second trophy, #3485) |
| 7 | The Wither | Healer; Melee | Starheart focus; Tithe Jaw (second trophy, #3485) |
| 8 | The Ender Dragon | Summoning; Melee | Perch crystal; Seal Plumb (second trophy, #3485) |
| 9 | Sapper Leviathan, Crane Foreman, Iron Harrier | Sentinel, Ranged, Melee (to re-set) | Sapper's jaw, Wrecking ball, Harrier's talon |
| 10 | Escapement, Crucible Wyrm, Arc Tyrant, Prism Choir | Sentinel, Summoning, Ranged, Healer | Escapement plate, Wyrm core, Tyrant's coil, Choir prism |
| 11 | The Echoes | Magic | Echo focus |

Each boss's trophy is one slot of its drop manifest (the `slot` column of its row in `ledger/bosses.csv`, beside its
painting, disc, dye, material and Artefact): the part and its trophy material (`tconstruct:hammer_head@exile_tinkers:tolling_bell`)
once the part exists, `todo #2984` until then.
`tools/textures/boss_checks.py --drops` checks it, and that a built loot table drops it (#2518).

**Who gets which (fewer clicks).** Each player's drop is the trophy for their most-trained archetype: the one whose
skills hold the most XP. The boss's trophy goes to that player if it matches; otherwise they get the boss's material
and core as usual. The Tinker-Smith trades a trophy part for another boss's part of the same rung for coin, so nobody
farms a boss for the wrong part. Recommended over a choice screen at the pedestal: no new screen, and no extra
decision.

**Built (#2984, uncompiled):** the rule is `FightArchetype.mostTrained` and the swap `TrophyLadder` in exile-rules
(`combat/`); a tie counts for every archetype in it, and Throwing and Siegecraft count for none. A trophy is a Tinkers
part of the boss's own trophy material, one nothing can cast or build (`craftable: false`, no fluid), whose trait is
the trophy's verb; the boss's loot table drops one for each fighter within 48 blocks it is for
(`exile_frontier:trained_fighters`), first kill always, repeats 10%. The ladder is data
(`data/exile_tinkers/exile_tinkers/trophies/<boss>.json`); the Tinker-Smith's Swap trophy button
(`exile_tinkers:trophy_swap`) trades a held part for the next one on its rung, 120 copper a rung. Built so far: the
Tolling hammer head (`exile_tinkers:tolling_bell`, Tolling, mended with bell shards), the Dead King's broad blade
(made from his core, #3045) and, from one table (`tools/progression/trophies.py`), every other boss above: its
material, ladder rung and a trophy loot table a loot modifier adds to the boss's own. Their verbs are in
DESIGN-CALLS § Trophy verbs. Their look is a recolour of Tinkers' sprites until each is drawn.

**Second trophies (Ian, 2026-12-13, #3485).** The Warden, the Wither and the Dragon each drop a second trophy, for
melee, from the same table: the Tendril Guard (large plate, Afterring), the Tithe Jaw (broad axe head, Withering) and
the Seal Plumb (hammer head, Smash). A fighter still takes one part, the one for their most-trained archetype; a tie
takes both. Each sits on its rung of the swap ladder like any other trophy.

## Findings

1. **Cataclysm left, but Acts 5 to 8 still lean on it.** The gear ladder and hooks still name Cursium (5, Maledictus),
   Ignitium (6, Ignis: "Act 6 has no Tinkers metal"), witherite and the Withering modifier (7, the Harbinger) and
   Enderite (8, the Ender Guardian). Those bosses left with the mod (DESIGN-CALLS, 2026-11-29), and #190 only covers
   regenerating outputs. Fix (#541): Act 6's gear verb is echo shard's Hushed (above). Withering moves to the Wither's
   own drop. Enderite comes from outer-End ore through the ore table, with Displace as its verb. Cursed moves to the
   Dead King's necrotic bone or is cut. The Act 5 to 8 Cataclysm rows in `families/bosses.md` are struck.
2. **Quivers twice.** The Calamity section gives the classes "quivers and sheaths" as accessory families. Quivers is
   already the Tailoring Leatherworker's perk at 50 (it sorts arrows and grows the ammo slots). Fix: Quivers stays
   Tailoring's. The Rogue's family is bandoliers (the Knife bandolier), the Healer's censers, the Bard's reeds and
   strings (instrument parts, not accessories).
3. **Whips and sentries had no act.** The Magic tab names whips and four sentries but no act for them. This pass
   gives them acts (above).
4. **Act 0 trained no Archery.** The longbow is Act 1. The Sling fixes it. Summoning still starts with Iron's summon
   spells (magic-by-act 6), and Performance with the Brass horn at Act 1 (Ian cut the Hide drum).
5. **Melee gets no new tool type after Act 3.** That is by the rules: later acts give melee verbs through materials
   (steel's forging, knightmetal, Hushed, Displace, Tensium) and trophies. The mace and quarterstaff fill the early
   blunt gap Ian named. Ian's card (2026-12-06, #2488) allows a few new forms where an archetype has nothing new for
   several acts: the content census (`balance/census.md`) found melee and ranged with no form or trophy part in Acts
   6 to 8, so the Flail and the Repeater open at Act 7. Every archetype now gets a new form or trophy part at least
   every third act.
6. **The Stone warden is Summoning's tank.** It taunts, and so does the Challenge gorget. They don't collide: one is a
   construct you send, the other a block you make. Recorded so nobody merges them.

## What's needed to build it

- **Exile Tinkers tool types:** Sling, Quarterstaff, Mace, Throwing knife, Chakram, whips, Brass horn and Lute (#542;
  the Rogue and Bard verbs are #185); Flail and Repeater (#2488).
- **Skills:** the 30-skill layout's perk trees (#547) and its code (#548).
- **Trophy parts:** one per boss as above, plus the drop rule and the Tinker-Smith swap (#543). The bosses that don't
  exist yet get their parts when they're built.
- **Traits and fixes:** Hushed, Displace and the amethyst broadhead go into the Cataclysm fix (#541).
- **Accessories:** Weighted pommel, Challenge gorget, Fletcher's satchel and Knife bandolier join the Curios pool as
  Exile Core items (#543). Built (#2985): `combat/ClassAccessories` (pommel strike, challenge), `FletchersSatchel`,
  `KnifeBandolier` (Exile Tinkers throws the knife, `compat/BandolierThrow`); their 16 px sprites are still owed.
- **Core rule:** Wireless resupply on `AmmoRefill` (#543): built, `compat/ae2/WirelessResupply` (docs/ammo-and-turrets.md).
