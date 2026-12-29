# Aether family: The Aether (`aether` 1.5.10), Integrated Aether (`integrated_aether` 1.0.2), Enhanced Extinguishing

Fitted 2026-11-29 to Ian's verdicts on [the proposal](../../inspiration/2026-11-29-the-aether.md): Acts 5-7, opened by
the Gale Orrery, gated by a dimension-lock hook, bosses as side bosses with plans later, the drafted roles and cuts.
Ian chose 1.5.10 plus Integrated Aether over porting The Aether II (no 1.21.1 build). Ledger: `ledger/aether.csv`
(530 rows, every one of the 629 item and block ids covered). Generator: `tools/progression/generators/aether/gen_aether.py
INDEX_DIR` (index_jars.py output for the three jars) rewrites the ledger, the Aether's recipe rule file and the data pack files below.

## The act ladder

| Act | Band | What | Lock |
| --- | --- | --- | --- |
| 5 | 36-45 | Portal; surface (skyroot, holystone, zanite, ambrosium, aerclouds, moas); outposts; bronze dungeon, **Slider** (40) | Gale Orrery slain (`aether:exile/orrery_slain`: the kill, or holding its Gimbal) |
| 6 | 45-55 | Gravitite (diamond-tier pick); silver dungeon, **Valkyrie Queen** (50); Keepers of Winds and Tides | Level band, harvest tier |
| 7 | 55-65 | Gold dungeon, **Sun Spirit** (60); the Meridian Observatory, Hand of Suns and the Meridian | Level band |

## What changes

- **Portal.** Glowstone frame and water, as the Aether has it, and it lights **only in the Welkin**, above the clouds
  (Ian, 2026-12-01: "you have to build your portal up there"; `[Modpack] Sets portal return dimension` in
  `aether-server.toml`, `docs/welkin.md`, #1610). The Aether's portal goes between the Aether and the Welkin. The gate is on travel: Exile Core's new **dimension
  locks** (`world/DimensionLocks.java`, data `exile/dimension_locks/aether.json`) refuse any player without the
  advancement, showing the Gimbal as a "want" Cue. Why not a frame block: the Aether builds return portals of
  hard-coded glowstone but checks frames against `aether:aether_portal_blocks`, so a swapped tag strands players.
  The lock is general: any later dimension gets one JSON file.
- **Configs** (`pack/config/aether-{common,server,client}.toml`): no starting portal or startup loot, no ruined
  portals, Immersive Portals compatibility off (so travel fires NeoForge's event), `Debuff non-Aether tools` off (Tinkers tools
  mine Aether blocks at full speed), ambrosium not edible, gummy swets feed rather than heal, no golden feather or
  valkyrie cape in loot, accessory and skins buttons hidden.
- **Recipes** (176 removed, by Exile Core's recipe rules: `data/exile_core/exile/recipe_rules/progression/aether.json`): every gear, glove, trim, dart,
  accessory and parachute recipe; all 97 Altar repairs; the 9 Freezer recipes; the 10 Altar enchantings; the skyroot
  buckets; the book of lore. Five Altar conversions moved to Botania's mana pool (`recipe/exile/infusion/`):
  enchanted gravitite 5000 mana, golden aercloud 2000, healing stone 1500, quicksoil glass 1000, enchanted berry 500.
  Kept: the Incubator, placement conversions and bans, icestone freezing, swet-ball grass spreading, ambrosium on grass.
- **Loot** (22 Aether and 26 Integrated Aether tables): gear, accessories, parachutes, life shards, skyroot buckets,
  XP bottles, potions and vanilla arrows out; emeralds and diamonds to gold coins. The three dungeon reward chests also pay gold coins
  plus the act's material (zanite 4-8, enchanted gravitite 2-4, ambrosium blocks 2-4).
- **Tags.** `aether:slider_damaging_items` gains Tinkers' pickaxe, sledge hammer, vein hammer and pickadze
  (`required: false`). `minecraft:needs_diamond_tool` gains gravitite ore (the Aether gave it iron), a minecraft tag
  file the vanilla family should fold into its own if it ever writes one.
- **Core data.** `foods/aether.json` (8 foods), `furniture/aether.json` (8 pieces), `skill_xp/aether.json` (Mining for
  holystone, icestone and the ores; Logging for skyroot and golden oak; Farming for berry bushes). Exploration XP for
  entering the Aether and the dungeons is not wired (no per-place Exploration table yet).

## Cuts

| Cut | Replaced by |
| --- | --- |
| All Aether tools, weapons, armour, gloves and trims, darts and shooters, the phoenix bow, staffs, lances, hammers | Tinkers + Apotheosis (zanite and gravitite are Exile Tinkers materials) |
| 20 accessories (capes, pendants, rings, shield of repulsion, regeneration stone, iron bubble, golden feather) | Curios accessories (Artifacts, Exile Core's pool) |
| Golden and cold parachutes | Aerclouds, and Exile Tinkers' wings from the Orrery Gimbal |
| Life shards | Exile Core's food-variety hearts (#21) |
| Altar | Tinkers repair; Botania's mana pool for its conversions |
| Freezer | Vanilla ice, packed ice, blue ice and obsidian |
| Overworld ruined portals | The dimension lock |

## Materials (#633, #634)

| Material | Verb | Where |
| --- | --- | --- |
| Zanite | Cling: a zanite tool used on a block while falling bites in and stops the fall | `exile_tinkers:zanite`, `ClingModifier` |
| Gravitite | Uplift: a full hit throws the target about three blocks up | `exile_tinkers:gravitite`, `UpliftModifier` |
| Ambrosium | The light that burns in the Aether (its torches stay lit); the Incubator's fuel | the Aether's own |
| Golden amber | Seals: the Alchemy bench's sealed finish, beside beeswax (C11; Ian kept it) | `exile_core/exile/alchemy_finishes/aether.json` |
| Icestone | Freezes the fluids beside it, water to ice and lava to obsidian; a `room_cold` source | the Aether's own; `exile_core:room_cold` via the data pack |

Zanite, ambrosium and icestone changed from the drafts when each collided with a verb the pack already had (DESIGN-CALLS,
aether 1-4).

## Open (issues)

- Boss reworks ([plans](../../bosses/aether-side-bosses.md); Ian chose (b) for all seven and the Keepers split,
  2026-11-29): the Valkyrie Queen and Core's `ParryWindow` #731, the Slider #732, the four Keepers #734, the Sun Spirit
  #733, a gem per player #739.
- #671: monster levels by dimension and structure (the act bands have no effect until it lands).
- #636: the in-world checks, at the #632 boot.

## Requests to other families

- **vanilla:** keep `aether:gravitite_ore` in `minecraft:needs_diamond_tool` if you take over that tag file.
- **gear:** zanite and gravitite join the Tinkers material table (#633); the Aether's gear is in the cuts above.
- **botania:** five mana-infusion recipes now live under `data/aether/recipe/exile/infusion/`.
- **Module extension session:** the pack-wide "fire goes out in the Aether" extension builds on Enhanced Extinguishing.

## Design calls

None open: Ian settled the act, gate, bosses, roles, the boss reworks and the Keeper split on 2026-11-29. Defaults applied without a call: reward-chest
counts, mana costs, food numbers, Mining XP, and diamonds in Act 7 tables also becoming coins (no extra diamond source).

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

- **Candy cane.** The Aether's candy cane had no source: nothing makes or drops it but a kill with the Candy Cane
  Sword (`CandyCaneSwordItem`), which is cut, and the present gives gingerbread men. It is a `merge` row onto Create
  Confectionery's candy cane, and Macaw's red candy cane block takes that (ingredient swap).
- **Not merges:** carved stone, crystal leaves, golden oak leaves and the present share a name with a Chipped look, a
  crabapple tree's leaves and Supplementaries' gift box. Tinkers' Skyroot is a different tree with the Aether's
  wood's name (17 blocks, about 430 states, on the sky slime islands); a rename for Tinkers' set is proposed, as
  Goety's Rotten became Blighted.
