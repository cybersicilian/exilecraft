# goety: Goety - The Dark Arts as necromancy

Ian added Goety on 2026-11-29. Goety 3.2.3 (MIT) brings 1,505 items, 836 blocks, 186 mobs, 1,674 recipes and 32
structure sets. Most of that does jobs the pack already gives to another mod. This pass keeps the one verb nothing else
has, and cuts the rest by the family rules (README § "Rules every family follows").

Generator: `tools/progression/generators/goety/gen_goety.py INDEX_DIR`, rerunnable. It writes `ledger/goety.csv` and
everything under `datapacks/exile-progression/data/goety/`, plus one line in `exile_command`'s commandable tag. Matrix:
`matrix/goety.json`.

## Its one verb: bind the dead

From Act 5, beside the blood school, a necromancer raises zombies, skeletons, wraiths, vexes and their kin as
**servants**. Servants stay, level up, follow, guard and take orders. A conversion ritual turns a living mob into its
servant form. Iron's Raise Dead (a blood scroll from the Lich, Act 4) stays as the short-lived taste: it summons for a
fight, while Goety binds for good. This is Summoning's dark branch. Constructs and sentries stay Summoning's tech
branch (combat-classes.md).

- **Kept:** the Dark Wand (the necromancer's one caster), the Focus Bag, 25 foci that raise, call or command servants
  (`SUMMON_FOCI` in the generator), and the dark altar and its pedestals for summon, bind and convert rituals. Also
  the Totem of Souls and Soul Absorber as stand-ins (below), Goety's materials, scrolls (its research unlocks), six
  wood sets, the stone palettes and decor.
- **Servants obey the Command Post:** `#goety:servants` joins `#exile_command:commandable`.
- **Trains Summoning** on every summon (Core's XP hook, #99).

## What is cut, and what does the job instead

| Cut | Replaced by | Rule |
| --- | --- | --- |
| 102 elemental, utility and movement foci (fireball, lightning, ice, wind, blink, flight, grapple, tunnel, crafting, ender chest, heal...) | Iron's named spells and Ars' glyphs | 1: Cast has three modes, never two for one job |
| Robes, crowns, hats, capes, every armor set, sword, axe, scythe, dagger, hammer, mace, bow and crossbow | Tinkers + Apotheosis | 6 |
| 11 staffs | the Dark Wand | 2: they only discount soul costs and boost schools |
| Rings, amulets, charms, belts, the monocle, the focus pack | the Curios accessory pool | accessories are ours |
| Servant mount armour (iron, gold, diamond, netherite ravager, trampler and warg armour) | none: servants keep their own hide | 2 |
| Witch brewing: brew cauldrons, ladles, brews, brew bag (27 brewing and 6 cauldron recipes) | Exile Core alchemy, the brewing family | 1 |
| 54 enchanting rituals (they cost vanilla XP levels) | Apothic Enchanting | 1, 8 |
| 20 locating rituals, the Arca Compass, the teleport ritual | the maps and the atlas (#485, #520) | 1 |
| Haunted Broom, Flying Ointment, the flight focus | Act 9 flight (the Flügel Tiara, Exile Tinkers' wings) | finite early |
| 82 pulverize recipes | Create's crushing wheels and millstone | 1 |
| Dark anvils, Soul Mender, Repair Putty | Tinkers repair | 1 |
| Villager and trader conversions (witch, warlock, ravaged, neollager, reprobate), cow-to-mooshroom, pig-to-hoglin | none: villagers are townsfolk (Exile Commons) | a ritual never turns a townsperson into a servant |
| The storm ritual | the weather mod | weather has one owner |
| Potion of Transformation (the lich form) | none | the lich ignores hunger, which the meals system rests on (call 3) |
| The Black Book and Goety's Patchouli books | the Ledger | 4 |
| Treasure Pouch | loot tables and Lootr | random loot from nothing |

Hidden, not cut: spawn eggs, model and state variants (`_inventory`, `_model`, `_active` and so on), the void spawner
(structure only), the stash urn (its recipe packs nine emeralds).

## Materials, units and recipes

- **forge: tags.** Goety 3.2.3 still names 1.20 `forge:` tags in about 180 recipes, and NeoForge 21.1 leaves those
  empty, so those recipes could not be made as shipped. Every kept recipe is rewritten to `#c:` (`FORGE_TO_C`), and
  its 1.20 `conditions` key becomes `neoforge:conditions`. `check_holes.py --family goety --all` shows no empty tags.
- **No emeralds (rule 8).** Emerald and emerald-block ingredients become jade and jade blocks. Loot emeralds become
  silver coins and emerald blocks gold coins. Loot loses vanilla gear, XP bottles, enchanted books, potions, the
  Totem of Undying and random enchanting.
- **Jade (rule 11):** the soul gem. It takes emerald's place in Goety's recipes. Jade ore is mined only in the
  Hardlands and Outlands mountains (`#goety:has_jade` replaced). It stays Goety's own biome modifier, not an
  `exile-ores` row, because those rows aren't bound to biomes.
- **Kept recipes that named a cut item** take something else: a cut focus becomes the Empty Focus, black iron armour and
  the shield become `#c:ingots/iron`, the leather helmet becomes `#c:leathers`, the redstone lamp (cut by vanilla)
  becomes glowstone, and the Alarming Charm becomes an echo shard.

## Places and bosses

Natural spawns are off (`neoforge:none` on `goety:mob_spawns`), as for Iron's Necromancer: Goety's mobs live in their
structures. Each structure's `has_structure` tag is replaced with its ring's biomes:

| Ring (acts) | Structures | Bosses |
| --- | --- | --- |
| Frontier (3-4) | Spider Den, Mangrove Tower, Blighted Shack | Brood Mother (mini, 3), the Crone (5, in the shack) |
| Hardlands (5-6) | Crypt (and its wings), Graveyard, Dark Manor, Sorcerous Keep, Royal Tribute, Buried Ritual (deserts), Ominous Blacksmith and Black Assembly (6), Wind Shrine (6, also Outlands mountains) | the Vizier and Skull Lord (5), the Heresiarch (6), Redstone Monstrosity and Hurricane (minis, 6) |
| Nether | none | the Apostle (7): the sabbath ritual, now lit with the Wither's Nether Star instead of a netherite ingot; the Wither Necromancer (elite, 7) |
| The End | Final Terminal | the Ender Keeper (8) |

The bosses family owns first-kill drops and cores (#566). Goety's structures join the Exile Lens tour and overlap
check (#569).

## Hooks and open work

- **#645:** soul energy becomes Resonance (a Resonance Bridge adapter). Until it lands, the Totem of Souls and the Soul
  Absorber are the stand-in (`hook`). Afterwards the Absorber is cut, because Draw has three sources.
- **#646:** Goety's crafting rituals move to Ars' apparatus. The dark altar keeps summon, bind and convert rituals,
  which need a living mob.
- **#647:** in-game checks at the #632 boot: what each kept focus summons, Goety's configs (raid waves, the lich and
  villager conversion off by config too), the Command Post, the 98 MB jar against the memory budget (#443), and its
  "Resonance Crystal" block renamed in #385.
- **The gear family:** Goety's metals (cursed metal, dark alloy, pale steel) are Tinkers material candidates. Their roles
  are in material-roles.md.
