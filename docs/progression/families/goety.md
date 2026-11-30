# goety: Goety - The Dark Arts as necromancy

Ian added Goety on 2026-11-29. Goety 3.2.3 (MIT) brings 1,505 items, 836 blocks, 186 mobs, 1,674 recipes and 32
structure sets. Most of that does jobs the pack already gives to another mod. This pass keeps the one verb nothing else
has, keeps its spells (Ian's call), and cuts the rest by the family rules (README § "Rules every family follows").

Generator: `tools/progression/generators/goety/gen_goety.py INDEX_DIR`, rerunnable. It writes `ledger/goety.csv` and
everything under `datapacks/exile-progression/data/goety/`, plus one line in `exile_command`'s commandable tag. Matrix:
`matrix/goety.json`.

## Its verbs: bind the dead, and cast from a focus

From Act 5, beside the blood school, a necromancer raises zombies, skeletons, wraiths, vexes and their kin as
**servants**. Servants stay, level up, follow, guard and take orders. A conversion ritual turns a living mob into its
servant form. Iron's Raise Dead (a blood scroll from the Lich, Act 4) stays as the short-lived taste: it summons for a
fight, while Goety binds for good. This is Summoning's dark branch. Constructs and sentries stay Summoning's tech
branch (combat-classes.md).

- **Kept:** the Dark Wand (Goety's one caster), the Focus Bag, all 127 foci, and the dark altar and its pedestals.
  The 25 foci in `SUMMON_FOCI` raise, call or command servants and train Summoning. The other 102 are Goety's spells
  and train Channeling (Ian, 2026-11-29: "Keep its spells too"). That makes Goety magic's fourth cast mode, beside
  Iron's named spells, Ars' composed spells and Neo Vitae's held sigils. Each focus opens at the act of its ritual's
  craft type (`CRAFT_ACT`: Nether rituals at 5 or 7, sky and storm at 6, End at 8). The flight focus waits for Act 9:
  its ritual takes a prometheum ingot in place of one shulker shell. Pulverize stays as a spell. Also
  the Totem of Souls and Soul Absorber as stand-ins (below), Goety's materials, scrolls (its research unlocks), six
  wood sets, the stone palettes and decor.
- **Servants obey the Command Post:** `#goety:servants` joins `#exile_command:commandable`.
- **Trains Summoning** on every summon (Core's XP hook, #99).

## What is cut, and what does the job instead

| Cut | Replaced by | Rule |
| --- | --- | --- |
| Robes, crowns, hats, capes, every armor set, sword, axe, scythe, dagger, hammer, mace, bow and crossbow | Tinkers + Apotheosis | 6 |
| 11 staffs | the Dark Wand | 2: they only discount soul costs and boost schools |
| Rings, amulets, charms, belts, the monocle, the focus pack | the Curios accessory pool | accessories are ours |
| Servant mount armour (iron, gold, diamond, netherite ravager, trampler and warg armour) | none: servants keep their own hide | 2 |
| Witch brewing: brew cauldrons, ladles, brews, brew bag (27 brewing and 6 cauldron recipes) | Exile Core alchemy, the brewing family | 1 |
| 54 enchanting rituals (they cost vanilla XP levels) | Apothic Enchanting | 1, 8 |
| 20 locating rituals, the Arca Compass, the teleport ritual | the maps and the atlas (#485, #520) | 1 |
| Haunted Broom, Flying Ointment, the flight focus | Act 9 flight (the Flügel Tiara, Exile Tinkers' wings) | finite early |
| Dark anvils, Soul Mender, Repair Putty | Tinkers repair | 1 |
| Villager and trader conversions (witch, warlock, ravaged, neollager, reprobate), cow-to-mooshroom, pig-to-hoglin | none: villagers are townsfolk (Exile Commons) | a ritual never turns a townsperson into a servant |
| The storm ritual | the weather mod | weather has one owner |
| The Black Book and Goety's Patchouli books | the Ledger | 4 |
| Treasure Pouch | loot tables and Lootr | random loot from nothing |

Hidden, not cut: spawn eggs, model and state variants (`_inventory`, `_model`, `_active` and so on), the void spawner
(structure only), the stash urn (its recipe packs nine emeralds).

## The lich form (#669)

The Potion of Transformation stays as a late reward (Act 8: its ritual takes an End Crystal, a Totem of Undying and
an enchanted golden apple). Ian, 2026-11-29: "it's a worthy reward - so their housing multiplier becomes all that
matters anymore, and food doesn't matter. (it should also remove other human needs too)". The Exile Core hook (#669)
turns off a lich's hunger, stomach, thirst, continence, sleep and temperature needs, and its skill multiplier comes
from the home score alone. Until the hook lands, Goety's own lich rules apply.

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
- **Kept recipes that named a cut item** take something else: black iron armour and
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
- **#669:** the lich form in Exile Core (above).
- **#647:** in-game checks at the #632 boot: what each kept focus summons, Goety's configs (raid waves, the lich and
  villager conversion off by config too), the Command Post, the 98 MB jar against the memory budget (#443), and its
  "Resonance Crystal" block renamed in #385.
- **The gear family:** Goety's metals (cursed metal, dark alloy, pale steel) are Tinkers material candidates. Their roles
  are in material-roles.md.
