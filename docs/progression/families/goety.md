# goety: Goety - The Dark Arts as necromancy

Ian added Goety on 2026-11-29. Goety 3.2.3 (MIT) brings 1,505 items, 836 blocks, 186 mobs, 1,674 recipes and 32
structure sets. Most of that does jobs the pack already gives to another mod. This pass keeps the one verb nothing else
has, keeps its spells (Ian's call), and cuts the rest by the family rules (README § "Rules every family follows").

Maintain the ledger in `ledger/goety.csv`, progression recipes in `datapacks/exile-progression/data/goety/`
and the matrix in `matrix/goety.json`. Check the effective routes with `tools/progression/test_focus_routes.py`.

## Its verbs: bind the dead, and cast from a focus

From Act 5, beside the blood school, a necromancer raises zombies, skeletons, wraiths, vexes and their kin as
**servants**. Servants stay, level up, follow, guard and take orders. A conversion ritual turns a living mob into its
servant form. Iron's Raise Dead (a blood scroll from the Lich, Act 4) stays as the short-lived taste: it summons for a
fight, while Goety binds for good. This is Summoning's dark branch. Constructs and sentries stay Summoning's tech
branch (combat-classes.md).

The schools open in two steps (pacing, 30 Nov 2026): the necroturgy rituals, magic, forge and divination at Act 5
(necroturgy's apparatus foci at Act 6, pacing move `frost-and-deep-foci`); the elemental
schools (frost, overgrown, deep, geoturgy, adept Nether) at Act 6, where every apparatus recipe of an Act 6 school (sky and
animation too) takes an echo shard from the Warden's ancient cities (`CRAFT_ACT` and `ACT_KEY` in `gen_goety.py`).

- **Kept:** the Dark Wand (Goety's one caster), the Focus Bag, all 125 filled foci and the Empty Focus, and the dark altar and its pedestals
  for summons, bindings, conversions and storms. A focus can be made at the Arcana Bench, at the Enchanting
  Apparatus or in a storm ritual.
  The 23 summoning foci in `SUMMON_FOCI` raise, call or command servants and train Summoning. The other 102 are Goety's spells
  and train Channeling (Ian, 2026-11-29: "Keep its spells too"). That makes Goety magic's fourth cast mode, beside
  Iron's named spells, Ars' composed spells and Neo Vitae's held sigils. Each focus opens at the act of its ritual's
  craft type (`CRAFT_ACT`: Nether rituals at 5 or 7, sky and storm at 6, End at 8). The Flight Focus waits for Act 9:
  its apparatus recipe takes an aluminium ingot, a shulker shell and an End ship wing membrane among other materials. Pulverize stays as a spell. Also
  Goety's materials, scrolls (its research unlocks), five
  wood sets (its pine is merged into Meadow's, #1403, below), the stone palettes and decor.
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
| Haunted Broom, Flying Ointment | Act 9 flight (the Flügel Tiara, Exile Tinkers' wings) | finite early |
| Dark anvils, Soul Mender, Repair Putty | Tinkers repair | 1 |
| Totem of Souls, Soul Absorber (#645) | the body's one Resonance bar; Draw's three sources | magic-roots: Hold, Draw |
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
from the home score alone. The hook is in: Exile Core's `body.Needs` takes Goety's `LichdomHelper.isLich`
(`compat/goety/GoetyLich`), and while it holds, calories stop draining (no starving or slowdown), continence stops
filling, the whiteout's chill never bites, and the meals half of the skill-XP multiplier sits at x1, so the home
alone sets it and XP keeps coming at zero calories. Exile Core has no thirst or sleep need; Goety itself holds a
lich's food level and resets its time since rest. Sickness (food poisoning, lung and Resonance sickness) still
applies: those are hazards, not needs. The Ledger's reckoning reads "Lich: no bodily needs".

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
- **Kept recipes that named a cut item** take something else: black iron armour, the shield and the iron sword
  become `#c:ingots/iron`, the leather helmet becomes `#c:leathers`, the stone sword cobblestone, the bow string, the
  redstone lamp (cut by vanilla) glowstone, the piston Create's mechanical piston, and the Alarming Charm an echo
  shard. Cut regalia become the Goety material they were made of: staffs and the malefic helm a cursed ingot, the
  necromancer's cape and the Crone's hat occult fabric, the necromancer's crown a soul emerald, the warlock's sash a
  wartful egg, the scythe a pale steel ingot. Tridents (gear) become nautilus shells. The Twilight Forest variant of
  the bulwark focus is off (its scepter is cut); the plain recipe stays.
- **Forge's `forge:nbt` ingredient** (four recipes) can't load on 1.21. The healing, weakness and slow-falling potions
  become their brewing reagents (glistering melon, fermented spider eye, phantom membrane), because brewed potions are
  not made here. Pure unholy blood becomes a `neoforge:components` ingredient on its custom data.

## Making a Focus (#3751)

| Station | Filled Foci | What to Bring |
| --- | ---: | --- |
| Arcana Bench | 43 | The grid ingredients, often an Empty Focus or a simpler focus |
| Enchanting Apparatus | 77 | A reagent, pedestal ingredients and Source |
| Dark Altar | 5 | A thunderstorm under open sky and the ritual ingredients |

Make the wand, bag, pedestals and altar at the Arcana Bench. A totem recipe makes four blanks there.
A Cursed Infuser makes one blank from one amethyst. An empty focus carries no spell.

Soul Light branches into Glow Light and Soul Bolt. Glow Light leads to Illuminate. Soul Bolt is the
reagent for Magic Bolt, Ghost Fire, Skull and Magic Sword. Magic Sword also takes a Vexing Focus,
so it opens at Act 6. Keep the five weather rituals at the Dark Altar.

## Crafting on the Apparatus (#646)

Ars' enchanting apparatus is the one assemble-around-a-core station (magic-roots.md, "Shape"), so Goety's crafting
rituals (`goety:craft`) are apparatus recipes under `data/goety/recipe/apparatus/`, and the original rituals are off.
The activation item is the reagent and the ingredients sit on the pedestals (none needs more than eight). Goety's
soul cost is souls per second over the ritual's duration, and 1 soul = 1 Source (= 1 R), so `sourceCost` is their
product: 10 for most, 1,500 at most. Each result keeps the act of its ritual's craft type (`CRAFT_ACT`). The
apparatus doesn't read Goety's research: the 28 moved rituals that asked for a scroll's research (haunting, front,
floral, bygone and others) are gated by their act and ingredients instead, and the scrolls still gate the altar's
summon and convert rituals.

130 crafting rituals moved (126 results). The dark altar keeps 60 rituals: the 54 that summon, bind or convert a
living mob (25 `summon_tamed`, 10 `summon_tamed_no_variant`, 9 `convert_tamed`, 8 `convert_complete_tamed`, the 2
sabbath summons of the Apostle), the five storm foci, and the lich potion, which sacrifices a mob.

Goety's craft types are where the altar must stand. Most of them can be met with blocks around the altar instead of a
place, so they move as they are. The ones bound to a place:

| Craft type (kept rituals) | Goety's rule | Call |
| --- | --- | --- |
| adept_nether (5), expert_nether (8) | the altar stands in the Nether | Moves. The Nether is in the ingredients already (ghast tears, blaze rods, soul sand, nether wart, magma, the Apostle's unholy blood). The magma bomb focus named none, so it takes a magma cream. |
| end (9) | the altar stands in the End | Moves. Chorus fruit, dragon's breath, the dragon head or the Ender Keeper's void echo are in each recipe; the end walk focus takes a chorus fruit in place of one shadow essence. |
| deep (5) | a waterlogged altar below sea level | Moves: each recipe already names the sea (kelp, pufferfish, prismarine, nautilus shells). |
| storm (5) | an open-sky altar, high up, in a thunderstorm | **Stays at the altar.** The thunderstorm is the ingredient, and no item carries the weather. |
| sky (9), frost (6), overgrown (10), geoturgy (4) | height, snow, jungle or depth, or else the right blocks around the altar | Move: the place was never required. |
| forge (30), magic (21), necroturgy (18), animation (5) | blocks around the altar only | Move. |

`PLACE` and `PLACE_ADD` in the generator hold this. A Nether, End or deep ritual that names nothing from its place
stops the generator, so a Goety update can't slip one through.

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

- **#645 (in):** soul energy is Resonance. Exile Core's `SoulEnergyMixin` answers Goety's `SEHelper` from the body's
  one bar at `ResonanceUnit.GOETY_SOUL` (1 soul = 1 R), kills no longer give souls (Draw has three sources), and
  `DarkAltarSoulsMixin` takes a ritual's soul cost from the casting player's pool. So the Totem of Souls and the Soul
  Absorber are cut; the Cursed Cage stays as a material, no longer needed under the altar.
- **#646 (done):** Goety's crafting rituals are apparatus recipes (above). The dark altar keeps the summon, bind and
  convert rituals, the storm foci and the lich potion. Until this pass every summon and convert ritual was off by
  mistake: their placeholder result (`jei_dummy/none`) is a hidden item, and the generator dropped any recipe whose
  result was hidden. They are back on.
- **#669 (in):** the lich form in Exile Core (above).
- **Config (#647):** `pack/config/goety/` turns off the totem's save, the soul bar, starter items, villager
  conversions, illager assaults and Goety's raid additions.
- **#647 (now #632):** in-game checks at the #632 boot: what each kept focus summons, Goety's configs (raid waves, the lich and
  villager conversion off by config too), the Command Post, the 98 MB jar against the memory budget (#443), and its
  "Resonance Crystal" block renamed in #385.
- **Goety's metals:** dark alloy and pale steel merge into cursed metal, the chain's one metal (DESIGN-CALLS
  materials 19, default 2026-11-30); the recipe and hide moves are #1083.

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

Every same-named pair `tools/progression/consolidate.py` listed for Goety was read in the index and the 3.2.3 jar
(recipes, loot, tags, the 389 structure templates' palettes, class strings). Not booted.

- **Merged (rule 1), as decor's consistency pass did.** Each keeps its block where a structure placed it, loses its
  recipes, is hidden, and drops the survivor:
  - the nine cut end stones (chiseled, cobbled with slab, stairs and wall, pillar, tiles with slab and stairs) into
    Stoneworks' of the same names (#320: the pack's stone variants are its). Both were stonecut from end stone. The
    Final Terminal places six of the nine, and Goety's end stone slate and chorus grass break into Stoneworks' cobbled
    end stone. Goety's End recipes that took one (dirty, grassy, grown and soiled cobbled end stone, chiseled bricks,
    the chorus and infused pillars, grassy and soiled tiles, 13 recipes) take Stoneworks': eleven by the ingredient swap
    table (`ingredient_swaps/pillars_arcana.json`, needs Exile Core rebuilt), and the stonecutting and smelting ones
    as data pack files, because those two copy their ingredient. The rest of Goety's End palette has no twin and stays;
  - cobbled dirt into Chipped's (no structure places Goety's, nothing took it);
  - the gold trapdoor into Supplementaries' (Goety's had no recipe; six Wind Shrine templates place it).
- **Same name, different thing (kept).** Red moss block: Goety's is packed red moss growth, the base of its slab,
  snowy forms and the Wind Shrine's courtyards; Chipped's is a look of vanilla moss. Skull pile: Goety's is a crafted
  building block in 59 crypt templates; Amendments' is two heads set on one another, with no item. Crystal ball:
  Goety's calls the Crone in the Blighted Shack and takes a taglock kit (`CrystalBallBlock`); DecoCraft's is an
  ornament. Plushie: Goety's 17 are loot rewards named for people, worn on the head (`curios:head`); Dusty Decorations' is a
  crafted toy.
  Pedestal: Goety's is the dark altar's; Supplementaries' shows an item. Renames went to the coordinator.
- **Awakened emerald in the emerald tags (not fixed here: `c:` tags are the materials family's).** Goety's jar puts
  `goety:magic_emerald` (made from jade) in `#c:gems/emerald` and its block in `#c:storage_blocks/emerald`. Almost
  Unified unifies `c:gems/{material}` and `c:storage_blocks/{material}` for emerald with `minecraft` first, so it
  would turn the awakened emerald into a plain emerald in every recipe and loot table (the dark altar would take a
  mined emerald; the cursed infuser would make emeralds from jade). The Tinkers smeltery melts either as emerald
  too, and its emerald modifier takes either. Fix: a `remove` entry for each in `data/c/tags/item/gems/emerald.json`,
  `item/storage_blocks/emerald.json` and `block/storage_blocks/emerald.json` (as `ingots/steel.json` removes biosteel).
- **Pine is merged into Meadow's (Ian, 1 Dec 2026, by card; #1621).** All 31 `goety:` pine ids have their own row at
  the end of `goety.csv`. Not booted.
  - The 22 pieces Meadow also has (log, wood, both stripped, planks, stairs, slab, fence, gate, door, trapdoor, sign and
    hanging sign with their wall forms, button, pressure plate, leaves, sapling and its pot, boat, chest boat) are
    `merge` rows into Meadow's of the same name.
  - Nine pieces have no Meadow twin and go with the wood. Five are `hide`, because Goety's templates place them and the
    block must stay registered: compacted pine planks (12 templates) and slab (46), thatched pine planks (22), the pine
    bookshelf (6) and lantern (6). Four are `cut` (no template places them): pine chest, trapped pine chest, pine
    firewood, snowy pine pillar.
  - All 25 `goety:pine/` recipes are off (`recipe_rules/pillars_arcana.json`). The two jade crystal lamps took a Goety
    pine fence, and the full lamp a snowy pine pillar: by the swap table they take Meadow's pine fence and a Meadow
    pine beam (the fence would have made both lamps one recipe).
  - Every placed Goety pine block drops Meadow's piece (27 block tables under `data/goety/loot_table/blocks/`; a piece
    without a twin drops Meadow's planks or slab, a plain bookshelf or lantern), and the Wind Shrine chest's pine logs
    and saplings are Meadow's. 59 templates are built of this wood (Wind Shrine, Blighted Shack, Ominous Blacksmith):
    they look as they did.
  - Trees: the `goety_pine` Dynamic Trees species is gone (`dt_woods/goety.json`, and its branch, leaves, sapling,
    seed, loot and names in Exile Core), and its share of the trees in hills and mountains grows `meadow_pine`
    (`trees/exile_core/world_gen/default.json`). Goety's static pine was already cancelled with every static tree.
  - Left for the Exile Core wood tools (they write Java lists): the Goety pine crate and crafting stump are still
    registered. Their rows are `merge` rows in `gear.csv`, the crate's recipe is off, and the stump drops Meadow's.
- **Rotten wood** keeps its set beside Spawn's; the coordinator renames it (lang).
