# Thirty skills: ten per area

> **Not a cap (Ian, 2026-11-29):** skills and perks are hidden until found, so asymmetry is fine and more skills are
> welcome, niche and comedic ones included. These 30 are the core; areas need not be equal and a skill's
> constellation need not be three branches of five. Each skill still needs real progression, perks, a passive bonus
> and no performance cost: [DESIGN-CALLS.md § skills: asymmetry is fine](DESIGN-CALLS.md#skills-asymmetry-is-fine-more-is-better-ian-2026-11-29).

Ian, 2026-11-29: skills should be spread more evenly across the combat classes, guns and the rest of magic
(spellcrafting, enchanting) need a home, and the total is "an even 30". This replaces the 21-skill layout of the skills
tab ([04-skills-and-perks.md](../handoff/design-doc/04-skills-and-perks.md)). Everything else in that tab stands
(three axes, one character level, perk constellations, feats, flat bonuses, tier levels 20, 45 and 70) unless a line
below changes it. The combat classes that use these skills are in [combat-classes.md](combat-classes.md).

Decided by Ian in the same session: the four classes with two skills each plus two shared skills; Warrior and Sentinel
are both melee; mace and quarterstaff join the blunt tools; Gunsmithing and Enchanting join Make; Husbandry, Foraging
and Hunting join Settle (with Gemcutting in Make); Siegecraft is the second shared Fight skill. Branch names are
placeholders, as the skills tab says of its own. The full perk trees are drafted in
[perk-trees-30.md](perk-trees-30.md) (#547).

## The layout

Each skill keeps the constellation shape: a free root and three branches of five.

### Fight

| Class | Skill | Trained by | Branches |
| --- | --- | --- | --- |
| Melee | **Warrior** | Every melee weapon in hand: swords, daggers, axes, scythes, maces, hammers, quarterstaves, spears | Sharp (Duelist and Reaver), Blunt (Breaker and Quake), Polearm (Phalanx and Lancer) |
| Melee | **Sentinel** (group role) | Taking hits in armour, blocking, holding a foe's attention | Shieldwall, Plate (with Juggernaut), Vanguard (taunts and cover) |
| Ranged | **Archery** | Bows, crossbows, slings | Marksman, Volley, Trapper (group role) |
| Ranged | **Gunnery** | Every firearm: Iron's Arms and Create: Gunsmithing | Pistoleer (sidearms), Long gun (rifles), Heavy (blunderbuss, gatling, launchers) |
| Magic | **Channeling** | Casting foci and tomes; spellcraft circles | Evoker, Battlemage, Spellwright (deck casting, with spellcraft.md) |
| Magic | **Warding** (group role) | Healing, warding and shielding allies; treating wounds | Mender (the Healer branch), Aegis (wards), Surgeon (Survivor from Defense) |
| Summoning | **Summoning** | Commanding constructs, whips and sentries | Conductor, Artificer, Keeper (sentries) |
| Summoning | **Performance** (group role) | Playing instruments in a fight | Herald (horn calls), Minstrel (lute songs), Chorus (duets, anthems) |
| Shared | **Throwing** | Thrown knives, chakrams, javelins, bolas | Rogue (Stealth), Javelin, Skirmisher (throwing on the move) |
| Shared | **Siegecraft** | Firing cannons and turrets by hand, setting siege charges, repairing defences in a raid | Gunner (Create Big Cannons), Sapper (charges, breaching), Fortifier (turrets, fire control) |

### Make

| Skill | Trained by | Change |
| --- | --- | --- |
| Smithing | Forging and casting | Gun seating moves to Gunsmithing |
| **Gunsmithing** | Gun plans on the assembly bench, the gunsmith's vise, fittings, bullets, repair and misfire (#491) | New |
| Engineering | Machines and multiblocks | No change |
| Arcana | Resonance machines, focus crystals, spellcraft writing, unravelling and copying | Enchanter branch moves to Enchanting; Socketwright to Gemcutting |
| **Enchanting** | Apothic enchanting, the Tinkers bridge (enchantments as modifiers), runes | New, with Arcana's Enchanter branch |
| Alchemy | Brewing | No change |
| Cooking | Cooking | No change |
| Construction | Building and furnishing | No change |
| Tailoring | Cloth and leather | No change |
| **Gemcutting** | Cutting gems on the lapidary wheel, setting them at the vise, jewels on the assembly bench, accessory combinations, rockhounding finds ([gemcutting-and-jewelry.md](../gemcutting-and-jewelry.md)) | New; takes Arcana's Socketwright and Mining's Heartstone |

### Settle

| Skill | Trained by | Change |
| --- | --- | --- |
| Mining | Breaking ore and stone | Heartstone moves to Gemcutting |
| Logging | Felling and bucking | No change |
| Farming | Crops, soil, crop and tree breeding | Herder and the animal half of Breeder move to Husbandry; foraging moves to Foraging |
| **Husbandry** | Livestock, bees, kept critters | New: Herder, bee breeding, animal genetics |
| **Foraging** | Wild plants, herbs, mushrooms, bug-net critters for jars and terrariums | New |
| **Hunting** | Tracking game, field-dressing for hides and meat, hunt trophies | New |
| Fishing | Catches | No change |
| Exploration | Surveying, bestiary, maps | No change |
| Trade | Townsfolk trade | No change |
| Agility | Movement | No change |

## Where the old pieces go

- **Blades, Blunt, Polearms** become Warrior. Their nine branches shrink to three, one per weapon kind, and the best
  nodes carry over. The moves at 20, 45 and 70 depend on the weapon you hold (lunge, slam or haft strike, and so on),
  so weapon feel stays. A weapon above your Warrior level swings slower. Reaver, Quake and Lancer fold into Sharp,
  Blunt and Polearm. Juggernaut goes to Sentinel's Plate. Rogue and Javelin go to Throwing.
- **Defense** becomes Sentinel, with the same moves (guard with any weapon, shield-edge parry, shield slide).
  Survivor's medicine goes to Warding's Surgeon branch.
- **Channeling's Healer branch** grows into Warding. Healing others trains Warding, not Channeling.
- **Summoning's Bard branch** grows into Performance.
- **Archery** loses firearms to Gunnery (#494 said firing trains Archery; it now trains Gunnery).
- **Turrets** still train nothing on their own kills (a machine). Siegecraft trains only on what you do by hand.

## Knock-on changes

- **Perk points.** 30 skills × 15 branch nodes is 450 nodes against about 100 points, about 22% (the 21-skill layout
  was about a third). Every character is a sharper specialist. #547 decides whether that stands or the points rise.
- **Flat bonuses.** Warrior takes the old melee row (+50% melee damage, +20% attack speed). Gunnery is +50% gun
  damage and +30% reload speed. Warding is +50% healing and +30% ward strength. Performance is +50% song duration and
  +30% Inspiration gain. Throwing is +50% thrown damage and +30% throw range. Siegecraft is +30% crewed-weapon reload
  and +30% charge strength. The new Make and Settle skills follow their area's pattern (#547).
- **Backgrounds.** Sellsword becomes Warrior and Sentinel. Fisher becomes Fishing and Throwing (spears). The new
  skills want backgrounds of their own (a trapper, a gunhand, a drover). #547.
- **Code (done, #548).** `Skill` is data: the 30 are constants in `libs/exile-rules`, and any other skill table file
  registers its skill, in its area or in Odd jobs. The 30 tables are generated from perk-trees-30.md by
  `tools/skills/gen_skills_30.py`. Saves with Blades, Blunt or Polearms XP add it into Warrior, and Defense becomes
  Sentinel; perks keep their place where the node id survived, and the rest are refunded as level-up offers.
