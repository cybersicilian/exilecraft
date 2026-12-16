# Gear family

Neo Tinkers' (`tconstruct`) and Mantle, Apotheosis, Apothic Enchanting, Apothic Attributes, Apothic Spawners, Create
Stuff 'N Additions (`create_sa`), Create Goggles, Better Combat, First Aid, ParCool, GraveStone, FTB Ultimine, and
vanilla's tools, weapons and armor. Ledger: `ledger/gear.csv` (598 rows). Audited 29 Nov 2026; wave 2 the same day. Generators:
`tools/progression/generators/gear/` (`ids.py`, `gen_gear.py`, `gen_ledger.py`, then `wave2_datapack.py`, `wave2_ledger.py`, `wave3_datapack.py`, `wave3_ledger.py`, `wave3b.py`).

## What was checked

- Every id in the content index for the 13 namespaces (1,241 items and blocks, all covered: 961 Tinkers, 97 Apotheosis,
  57 Apothic Enchanting, 81 Create SA, 24 Goggles and the rest), plus the vanilla gear ids.
- All 104 Tinkers material definitions against the Materials tab; every Tinkers recipe family (3,073 recipes: materials,
  alloys, casting, melting, casts, parts, tools, armor, 403 modifier recipes); its 39 worldgen pieces and loot.
- Apotheosis' 176 recipes, 15 loot tables, 96 affix loot entries, 48 gear sets, 36 wanderer trades, structures (tome
  towers, boss dungeons, rogue spawners), rarities and world tiers; Apothic Enchanting's 59 recipes and shelves.
- Every recipe of Create SA (91), Goggles (36), First Aid (7), ParCool (10), GraveStone (1); the installed configs of
  each mod (keys verified against `pack-run/server/config/`).
- Requests to gear in `families/*.md` (bosses, decor, late-tech, magic, nature, quark, storage, vehicles).

## Act ladder

| Act | Gear that opens |
| --- | --- |
| 0 | Part builder, tinker station, crafting station, pattern. Materials: wood, rock, flint, bone, leather, string, feather, slimewood (greenheart), earth slime. Pickaxe, hand axe, mattock, pickadze, kama, dagger, sword, javelin, fishing rod, shuriken, arrows; travelers' armor and shield. Earth slime island. GraveStone. |
| 1 | The smeltery (seared bricks, melter, heater, casting table and basin), sand casts. Iron, cast iron (Tinkers' pig iron reads cast iron), sky slime, slimesteel, copper by casting. Heavy tools (sledge hammer, excavator, broad axe, cleaver, scythe, battlesign), longbow, plate armor and shield, flint and brick, modifier worktable. Gem cutting and salvaging, simple reforging. Ultimine (Mining 10). |
| 2 | Gold casts (reusable). Rose gold, electrum, lead, silver. Crossbow, sky staff, silky cloth, modifier crystals. Tome towers, gem cases, sigil of socketing. |
| 3 | Bronze, amethyst bronze; Tinker's anvil. Enchanting opens (Apothic table from book, amethyst and bronze; seashelves), enchanted books become modifiers at the worktable. War pick, swasher. Defibrillator. |
| 4 | The foundry and quench: scorched bricks, foundry controller, alloyer. Steel, obsidian, ironwood and steeleaf (Twilight), blood slime island (ichor, bloodshroom). Slimesuit, hellshelves, tomes, library, reforging table, melting pan. |
| 5 | Cobalt, manyullyn, hepatizon, netherite (the Tinkers modifier with the bastion template), queen's slime, cinderslime, knightmetal and fiery (Twilight). Earth and ichor staffs, augmenting table. |
| 6 | Deepshelves and sculkshelves (echo resonators open the higher enchanting tiers), jeweled apple. **Hushed**, the echo shard trait: kills and footsteps make no vibration (#541). |
| 7 | Withering modifier (a wither skeleton skull at the worktable; R3, #541). |
| 8 | Ender slime island (enderslime, enderbark; ender-geode knightmetal clusters as late knightmetal), platinum, slime wings (the elytra replacement), endshelves, ender staff. Enderite (outer-End ore through the ore table) with **Displace**: a lunge ends behind the target, an arrow pulls it to you (#541). |
| 9-11 | Mythic rarity (Pinnacle band); new materials by hook. |

Apotheosis bands: Haven acts 0-1, Frontier 2-3, Ascent 4-5, Summit 6-8, Pinnacle 9-11 (world tier, set by act through a
hook, held down to the first act of the ring the player stands in: the lower of the two, Ian's Q2, 2026-12-16;
`WorldTiers`, checked every five seconds). Rarity materials: scrap metal 0, timeworn fabric 2, luminous shard 4, arcane sands 6, godforged pearl 9.

## What the data pack, configs and Core data change

Data pack (`datapacks/exile-progression/data/`, 717 files):
- **tconstruct**: 167 material recipes of the 59 cut materials removed (part builder values, casting, melting,
  composites), so the material table is the Materials tab's. Pig iron is cast iron: its material, melting and casting
  recipes read `#c:ingots/cast_iron` and `c:molten_cast_iron`, its own crafting and alloy are off, and a new casting
  recipe pours 90 mB molten iron over coal for a cast iron ingot. Brass alloy at the tab's 2:1. Off: the cheap
  netherite alloy and 17 alloys of metals the pack lacks; template duplication by casting; the six guide books;
  the Experienced modifier; the vein hammer; nahuatl; knightslime, soulsteel and cheese storage. The Emerald modifier
  is on again (Act 2), and the emerald reinforcement casts from molten emerald (2026-11-29: emerald is a gem). Tinkers' cobalt ore biome modifier is `neoforge:none`. Better Combat
  weapon attributes for 14 Tinkers weapons (`tconstruct/weapon_attributes/`).
- **minecraft**: 61 vanilla gear recipes removed (every tool, weapon and armor, netherite smithing, bow, crossbow,
  shield and its decoration, mace, fishing rod, shears, flint and steel, arrow, spectral and tipped arrows, turtle shell).
- **apotheosis / apothic_spawners** (Apothic Spawners dropped 2026-12-08: structures place no spawners): vanilla-gear smithing upgrades and salvaging, potion charms, the book, every spawner
  rune and spawner modifier removed; 96 affix loot entries and 36 wanderer trades disabled (vanilla and Twilight gear,
  emerald trades); boss dungeon, rogue spawner and tome tower chests rewritten (no gear, diamonds or emeralds; coins,
  iron, gold, gem dust, rarity materials, books); the unstable spawner gives nothing.
- **apothic_enchanting**: table from book, amethyst and bronze; emerald blocks to silver blocks in the sightshelf II and
  treasure shelf; off: inert trident and trident infusion, bottle o' enchanting, budding amethyst and echo shard infusions.
- **create_sa**: 82 of 91 recipes removed (all gear, jetpacks, exoskeletons, drones, gadgets, XP, the conversions);
  kept: coral revival, sponges, crying obsidian and name tag by haunting.
- **creategoggles**: every vanilla-helmet goggle and backtank recipe removed; the goggle trim template is made from goggles,
  brass sheets and cobblestone (the trim goes on Tinkers helmets, which are `#minecraft:head_armor`).
- **firstaid**: bandage and plaster removed (Core's bandage); painkillers, morphine and both injectors removed (Core's
  painkilling draught and stimulant flask, #1796); defibrillator from bronze, electrum and redstone (Act 3).
- **parcool**: guide recipe and join grant removed. **ftbultimine**: `excluded_blocks` adds `#minecraft:logs` (Logging
  and Dynamic Trees own trees) and `#exile_frontier:foundry_stone` (#65).

Configs: `pack/config/tconstruct-common.toml` (no starting book, no gravel-to-flint, no cheap netherite, no trader ancient
tools, no ingotless alloys), `pack/config/apotheosis/apotheosis.cfg` (manual world tiers off),
`pack/config/create-stuff-additions.toml` (its enchantments and drone
modules off), `pack/config/ftbultimine-server.snbt` (3 blocks until the Mining hook, tool required, no log stripping or
crop harvesting), `pack/config/firstaid-server.toml` (#80: head not fatal, no sleep heal, max health unscaled and
uncapped, injury debuffs off).

Core data: `exile/furniture/tconstruct.json` acts follow the ladder (part builder and tinker station Act 0, worktable
Act 1, scorched anvil Act 4, chests Act 0).

Wave 2 (holes, R3, R12):
- Off: 43 recipes that made or consumed cut items (vanilla-gear melting and part-builder recycling, Twilight
  arctic and naga recycling, nahuatl firewood, venombone casting, Apotheosis upgrade templates).
- Rewritten: gem cutting table (kama for shears), salvaging table (Tinkers pick head and small axe head for the iron
  tools), lure modifier (3 spider eyes for cheese ingots), and the cast iron and emerald reinforcement recipes now name
  fluids and results by id (`tconstruct:molten_iron`, `createbigcannons:molten_cast_iron`, the only fluid in
  `c:molten_cast_iron`; `tfmg:cast_iron_*`, materials' canonical cast iron; `tconstruct:molten_emerald`).
- `c:tools/knife` gains `tconstruct:dagger` (R12). Ledger: 18 trim templates (kept, loot at their structure's act;
  Tinkers armor takes trims through `tconstruct:armor_trim_modifier`), iron, golden and diamond horse armor (kept, mount
  armor), Tinkers lead, bronze and steel material rows, the Withering and Act 8 tier hooks, steeleaf at Act 4,
  knightmetal shard and cluster at Act 8; the goggles glob narrowed so the trim template is no longer cut.
- `check_holes.py --family gear`: 2 lines left, both false positives: `tools/materials/casting/pig_iron` outputs the
  material id `tconstruct:pig_iron` and `upgrade/lure` the modifier id `tconstruct:lure`; neither is an item.

## Cuts (full list in the ledger and `cuts.md`)

- Vanilla tools, weapons and armor: to the Tinkers tool of the same job (sword, pickaxe, hand axe, mattock as the shovel,
  kama as hoe and shears, travelers' and plate armor, longbow, crossbow, travelers' shield, javelin for the trident,
  sledge hammer for the mace until Exile Tinkers' hammer, Tinkers fishing rod, flint and brick). Arrows hidden: Tinkers
  arrows. The netherite template stays as the Tinkers netherite modifier's ingredient.
- 59 Tinkers materials (aluminum to wool) to the kept material of the same role; knightslime, soulsteel, cheese,
  nahuatl, venombone items; the vein hammer (FTB Ultimine is the one vein-miner).
- Create SA's gear to Tinkers gear; jetpacks to `create_jetpack`; grapplin' whisk to ParCool's hook; magnet to the
  Tinkers magnetic modifier; drones to Create contraptions; XP heap to Resonance.
- Create Goggles' helmets and backtanks: Create's goggles worn as an accessory, beside a Tinkers helmet (#918).
- Apotheosis potion charms (Core flasks), spawner runes and modules (spawners stay fixed), vanilla upgrade templates.
- First Aid's bandage and plaster (`exile_core:bandage`); its painkillers, morphine and injectors (the painkilling
  draught, grade III numbing like morphine, and the stimulant flask; #1796). Mending and Life-Mending leave the pool.

## Hooks needed (each becomes an issue)

Audit 2026-11-29 (#119): hooks 4, 5, 6, 7, 9 and 10 are open with nothing built; the others carry a status line.

1. **Exile Tinkers bridge: loot, mobs and enchantments as Tinkers builds**
   - What: affix loot as Tinkers builds with act-band materials; mobs (gear sets, zombies, piglins, trial-chamber mobs)
     spawn with Tinkers builds; enchantments to modifiers (Eterna tier, Quanta bonus slot or curse; Mending,
     Life-Mending and Capturing map to nothing; Twilight's fire_react, chill_aura, renewal and destruction too); gems to
     socket modifiers.
   - Why: 96 affix loot entries were off and trial-chamber equipment tables were empty, so nothing rolled gear.
   - Where: `mods/exile-tinkers` (#6).
   - Done when: a Frontier-band chest gives an affixed Tinkers sword and an invader zombie carries a Tinkers axe.
   - Status (audit 2026-11-29, #119): partly landed. Affix loot as Tinkers builds (`affix_loot_entries/`), the
     enchantment-to-modifier map and gems to sockets are in (README seam table). Vanilla melee spawn gear (zombies,
     piglins, wither skeletons, vindicators, vexes) becomes Tinkers builds through Tinkers' mob equipment
     (`mods/exile-tinkers/tools/gen_spawn_gear.py`, #145). 2026-12-01: spawn armour too (zombies, skeletons and
     piglins wear the Tinkers piece, with the same tier table as loot, `vanilla_armor.json`). Bows, tridents and
     crossbows stay vanilla in mobs' hands (their AI checks the vanilla item), but they never drop
     (`#exile_frontier:cut_from_drops/vanilla`) and can't be pickpocketed (Exile Core `progress/CutItems`).
     2026-12-02: the trial-chamber and Dungeons and Taverns mob-equipment tables are no longer emptied; the vanilla
     tables stand and `tools/progression/scrub_gear_loot.py` rebuilds their swords and armour as Tinkers builds, as
     for every other table. The Eterna/Quanta mapping is settled as not built (#1836, DESIGN-CALLS "Enchanting gaps",
     2026-12-07): Eterna and Quanta stay Apothic's, and reach a Tinkers tool through the book. A book enchanted at a
     stronger table holds a higher level, and the worktable turns that level into the crystal's modifier level.
2. **Exile Tinkers materials the pack adds**
   - What: definitions, traits and textures for brass, bellbronze, verdigris alloy, scorchsteel, starsteel, adamant,
     duratium, Enderite (8: outer-End ore through the ore table, trait Displace), the Hushed trait on echo shard (6) and
     the war-engine metals; rename and recolor pig iron as cast iron; hand
     forging copper at Act 0.
   - Why: Materials tab rule 4; bosses' request. Where: `mods/exile-tinkers`.
   - Done when: each has a Tinkers row in game and its act's tools can be built from it.
   - Status (audit 2026-11-29, #119): bellbronze and scorchsteel are materials; hand forging copper at Act 0 is the
     cold forging of #336. Ignitium and Enderite are void (Cataclysm left the pack). Open: brass, verdigris alloy,
     starsteel, adamant, the pig iron to cast iron rename (#934).
   - Material roles (#404, 2026-11-30): duratium leaves the list (machine frames only, C2) and so do the war-engine
     metals (drill carbide is tungsten's form, gunmetal merges into nethersteel, engine bronze is cut, C8). Verdigris
     alloy lands with Sunfed (stronger in daylight, C3) and adamant with Hardbite (faster on blast-resistant blocks,
     C7). Trait changes on Tinkers' own materials are overrides in `mods/exile-tinkers/.../data/tconstruct/tinkering/
     materials/`: cast iron Dense and no armor, manyullyn Insatiable, bronze Weatherproof (new modifier), rose gold
     Luck (the lapis Luck recipes are removed), steeleaf Harvest, fiery Fiery.
3. **Exile Tinkers tools and modifiers**
   - What: the hammer (fall-scaled smash, heavy core head, replaces the mace); Loyalty and Riptide for the javelin;
     wing membranes for End ships (vanilla elytra unwearable); a pneumatic drill modifier (Create SA, decor, late-tech drills); magnetic-anchor boots; a
     respirator helmet modifier (toxins; vehicles' gas mask); a bee-proof armor modifier; the boss-trophy
     modifiers (Cursed left with Cursium, #541); magic's foci, whips, mana-capacity trait, school wards, spellbound and autoloading
     modifiers; lead lining (radiation); the forging step.
   - Why: these carry the cut gear's jobs. Where: `mods/exile-tinkers` (#6).
   - Done when: the vanilla elytra, mace and goggle trim can be cut and each listed modifier applies at the worktable.
   - Status (audit 2026-11-29, #119): the hammer is the warhammer with Smash (`modifier/SmashModifier`), and the
     forging step is in (#141). Cursed and the boss-trophy modifiers are void with Cataclysm. The rest is open.
4. **Withering modifier from a wither skeleton skull (R3, #541)**
   - What: a Tinkers modifier, wither on hit, from `minecraft:wither_skeleton_skull` at Act 7. Why: ruling R3 (Withering
     is gear's, the AE2 controller keeps the Nether Star); witherite left with Cataclysm. Where: `mods/exile-tinkers`, ledger row `mechanic:tconstruct:withering`.
   - Done when: a wither skeleton skull at the worktable adds Withering to a sword.
   - Status: done (#928). `exile_tinkers:withering` from the skull at the tinker station on a melee tool or worn armor;
     armor counters with wither and is immune to it. GameTests: `SetGimmickGameTest.withering*`.
5. **Act 8 mining tier**
   - What: a Tinkers harvest tier above netherite (tag `exile_tinkers:needs_platinum_tool` or similar) for platinum,
     ilmenite and spodumene, with the Act 8 materials in it. Why: no vanilla tier sits above netherite (vanilla and
     late-tech requests). Where: `mods/exile-tinkers` tier data. Done when: a netherite pick can't mine platinum ore and
     an Act 8 Tinkers pick can.
6. **Smeltery alloy tank locked until the Keeper's Crucible**
   - What: the smeltery melts and casts at Act 1 but alloys from Act 4. Why: Materials tab. Where: Exile Tinkers or Core,
     on `tconstruct:smeltery_controller`. Done when: an Act 1 player can't alloy.
7. **World tier from the act**
   - What: Apotheosis world tier set by the player's act (Haven 0-1 ... Pinnacle 9-11). Why: manual tiers are off.
     Where: Core. Done when: a player's tier changes as their act changes.
8. **Resonance for Apotheosis costs**
   - What: reforging, augmenting and Apothic enchanting levels cost Resonance. Why: XP is Resonance (#81). Where: Core
     `XpBridge`. Done when: the Apothic table takes Resonance, not levels.
   - Status (audit 2026-11-29, #119): built by #142 (Exile Tinkers `ResonanceCosts`, commit 07bb732c); lands with it.
9. **Ultimine range from Mining**
   - What: `ftbultimine:max_blocks_modifier` by level: 10 = 3, 30 = 8, 45 = 16, 60 = 24, 70 = 32, 85 = 48, 99 = 64 (config
     floor 3). Why: the cap is gated by Mining. Where: Core skills. Done when: Mining 30 mines 8.
   - Status: done (#932). `SkillEffects` adds `UltimineRange.bonus(level)` to the attribute; unit test `UltimineRangeTest`.
10. **ParCool actions from Agility**
    - What: learn actions by Agility level: 1 breakfall, hang on, climb up, crawl; 20 wall run, horizontal wall
      run; 30 slide; 40 wall jump; 45 fast run, long jump; 60 grapple, zipline; the rest at 10; then
      `enable_skill_tree_ui = false` in `parcool-server.toml`. Why: ParCool is the base of Agility. Where: Core skills.
      Done when: ParCool's own points are gone.
    - Status: done (#933). `AgilityRules.PARCOOL_LEVELS` holds the levels; Core's `compat/movement/ParCoolGate` cancels
      ParCool's `TryToStart` below them (a client reads the level `AgilitySync` sends). `enable_skill_tree` and
      `enable_skill_tree_ui` are false in `parcool-server.toml`. Tests: `AgilityRulesTest`, `ParCoolGateGameTest`.
11. **First Aid medicines to Core**
    - What: painkillers, morphine and the injectors become Core draughts once `ExileBody.treat` reads flasks; client
      `overlayMode = OFF` in `firstaid-client.toml` (key unverified). Why: one body system (#80). Where: Core. Done
      when: First Aid's medicines are hidden and Core's draughts heal parts.
    - Status (2026-12-09, #1796): done. The painkilling draught (meadowsweet and nightlace, Act 1; instant `dull_pain`)
      queues First Aid's painkiller, a grade III brew its morphine; the stimulant flask (coffee and sugar, Act 2; instant
      `stimulant`) gives its adrenaline injection, all through `ExileBody.medicate` and First Aid's own medicine
      context, so its HUD drops, addiction and withdrawal hold. The four items are cut and hidden. Healing parts stays
      the life flasks' and bandages' job. `overlayMode = OFF` ships in `pack/config/firstaid-client.toml`.
12. **Foundry stone breaker for Tinkers area tools**
    - What: Tinkers AOE tools (sledge, excavator) respect the foundry-stone breaker rule; Ultimine is excluded by tag
      already. Why: #65. Where: Core or Exile Tinkers break event. Done when: a sledge can't 3x3 foundry stone.
    - Status (audit 2026-11-29, #119): landed (`compat/FoundryBreakers`, the `#exile_tinkers:foundry_breakers`
      material tag, #65).

## Requests to other families

- **vanilla**: drop `minecraft:mending` (and `apothic_enchanting:life_mending`, `apothic_spawners:capturing`) from the
  enchanting, loot and trade tags; strip gear from every vanilla loot table, mob equipment, villager trade and piglin
  barter; rewrite recipes that consume cut gear (dispenser's bow to `#c:tools/bow`, carrot and warped-fungus sticks to
  `#c:tools/fishing_rod`, anything using shears or flint and steel); decide `minecraft:enchanting_table` (the Apothic
  table is the one to craft). Keep the netherite template's duplication recipe.
- **materials**: Create's brass mixing at 2:1 like Tinkers' now; a Resonium tag for the enchanting table; `c:molten_cast_iron`
  is now what Tinkers melts cast iron into (vehicles' request is met); `#c:ingots/knightmetal` for Almost Unified.
- **twilight**: confirm ironwood, steeleaf, knightmetal and fiery as Tinkers materials (kept), knightly cut; Twilight
  gear affix entries are off.
- **whoever owns `pack/`**: Apothic Spawners can leave the manifest (its module is cut and inert).
- **magic**: Tinkers' sky, earth, ichor and ender staffs are ready as focus bases.
- **create-core**: Create SA no longer makes experience nuggets.

## Requests received, and what gear would add

| From | Asked | Gear's answer |
| --- | --- | --- |
| bosses | Materials Cursium (5), Ignitium (6), Witherite (7), Enderite (8), crab shell (2) | After Cataclysm left (#541): Act 6's verb is Hushed on echo shard, Enderite (8) comes from outer-End ore with Displace, Withering from a wither skeleton skull; Cursium, Ignitium and Witherite are cut; crab shell no (amethyst bronze) |
| bosses | Modifiers Horned, Stormcall, Void Rune, Tidal Hook, Venom, Frostbreath, Thousand Metals, Solar Flare, Earthrend, Rallying; loot roll | Add all ten as boss-trophy modifiers (one verb each); loot roll is hook 1 |
| late-tech | Drill head and jetpack module modifiers, magnetic-anchor boots, rows for adamant, duratium, titanium alloy | Add one pneumatic drill modifier (shared with Create SA's drill and decor's drills) and anchor boots; adamant and duratium in hook 2; no jetpack module (jetpacks are vehicles); titanium alloy no |
| magic | Foci (head, shaft, binding), whips, mana-capacity armor trait, school wards, spellbound and autoloading crossbow modifiers | Add all; foci build on the Tinkers staffs |
| quark | Throwing modifier for the pickarang; arrows and quiver outside the rule | Tinkers' Throwing ability already does it; torch and rope arrows and the quiver stay as ammo and carry |
| storage | A certus or fluix Tinkers material | No: Act 7 already has starsteel and adamant; certus and fluix stay machine materials |
| nature | Bee-proof armor modifier; scoop; Ultimine off branches | Add the modifier; the scoop stays a utility; branches are `#minecraft:logs`, excluded |
| decor | A drill modifier | The pneumatic drill modifier above |
| vehicles | Exile Tinkers respirator for the gas mask; aviator's goggles | Add a respirator helmet modifier (toxins); goggles are Create's, worn as an accessory (#918) |
| vehicles (wave 2) | Jetpack in the chest slot; plunger launcher a tool; Tinkers wings at Act 8 | The jetpack is vehicles' item: allowed if it gives 0 armor (set that in its config, gear does not own it); plunger is a tool; wings are Act 8 (slime wings, wing membranes in hook 3) |
| food | `tconstruct:dagger` in `#c:tools/knife`; Backstabbing and Garnished enchantments; Tinkers bacon | Dagger tagged (R12). Backstabbing becomes a dagger modifier (hook 3, unverified whether Tinkers has one already); Garnished enchantments map to nothing unless food lists them. `tconstruct:bacon` is the Tasty modifier's ingredient, kept; food may merge it into FD bacon if Tasty accepts `#c:foods/cooked_bacon` (no data change here) |
| create-core | Goggles kinetic readout; Respiration, Depth Strider, Reach; a dagger for knives | Tinkers already has `respiration`, `depth_strider` and `reach` modifiers (kept); goggles stay Create's, worn as an accessory (#918); dagger tagged |
| create-power | Diving/air helmet modifier; lead lining | Tinkers' Respiration is the diving modifier; lead lining in hook 3 |
| materials | Tinkers rows for cast iron (1), lead (2), bronze (3), steel (4); refined radiance, shadow steel; knightmetal | Rows written (`mechanic:tconstruct:material/*`, cast iron is `mechanic:tconstruct:cast_iron`). Refined radiance and shadow steel stay Create materials, not Tinkers. Tinkers' knightmetal reads `#c:ingots/knightmetal` (Twilight's wins) |
| twilight | (a) metal acts 4, 4, 5, 5; (b) fur lining; (c) naga scale plating; (d) TF enchantments; (e) mystic crown; (f) ender-geode knightmetal | (a) applied. (b, c) twilight's own ledger cuts `arctic_fur` and `naga_scale`, so their Tinkers recycling is off; if twilight keeps them, the modifiers join hook 3. (d) hook 1. (e) unchecked: twilight's item. (f) accepted as late knightmetal (Act 8) |
| vanilla | Trims and horse armor rows; Tinkers trims; trial-chamber mobs; heavy core; enchanting table; sightshelf; Act 8 tier | Rows written (R12); Tinkers armor takes trims (`tconstruct:armor_trim_modifier`), trim templates stay. Trial mobs in hook 1; heavy core is the hammer head (hook 3); the Apothic table is Act 3, the vanilla table stays yours at Act 6; sightshelf II uses a silver block (wave 1); Act 8 tier is hook 5 |
| weather (#876, #911) | Tinkers metal gear conducts storm lightning; a copper rod modifier draws strikes | Built: `modifier/Conduction` registers `SkyHooks.conductors` (each worn or held Tinkers piece with a part in `#exile_tinkers:conductive`, the metals) and `SkyHooks.rods` (`exile_tinkers:lightning_rod`, one upgrade slot on a helmet: a lightning rod and two copper ingots; copper's verb, it carries the charge). `ConductionGameTest` |
| storage | Curios slots of other mods | Gear has no Curios items; Frontier owns the slot list |
| nature (wave 2) | Bee Staff; Dynamic Trees species for Tinkers woods | The Bee Staff is nature's item: cut it if it does damage (gear rule). Slime-island trees (greenheart, skyroot, bloodshroom, enderbark) are structure-placed, a recorded exception to Dynamic Trees |

## Design calls

1. **Slime-island materials.** HANDOFF (28 Nov) says "Tinkers slime metals cut"; the newer Materials tab says the islands
   and their materials stay. Options: keep, or cut slimesteel, queen's slime and cinderslime. Recommend keep (the slime
   bosses tie into them). Applied: kept.
2. **Twilight metals.** The tab cuts every unlisted material, but the roster says Twilight's metals become Tinkers
   materials. Recommend keep the four. Applied: ironwood, steeleaf, knightmetal, fiery kept at Act 5.
3. **Feather.** Not on the tab, but arrows need fletching. Recommend keep (or list leather fletching). Applied: kept.
4. **Area tools beside Ultimine.** Options: cut the vein hammer only, or also the sledge and excavator (3x3).
   Recommend cut only the vein hammer: veining is Ultimine's, and 3x3 is a tool trait. Applied: vein hammer cut.
5. **Smeltery alloying at Act 1.** The tab opens the alloy tank at Act 4, but Create's mixer makes brass at Act 1.
   Options: lock alloying (hook 4), or let the smeltery alloy the same recipes from Act 1 as a second machine.
   Recommend lock. Applied: data unchanged, hook recorded.
6. **ParCool's own tree until the Agility hook.** Options: keep it (a second progression for a while), or unlock all
   moves now. Recommend keep. Applied: kept.
7. **Lure modifier input (wave 2).** Cheese is cut. Options: spider eyes, a raw fish, or cut Lure. Applied: 3 spider eyes.
8. **Ender-geode knightmetal (wave 2).** Options: cut the cluster, or keep it as late knightmetal. Applied: kept at Act 8.

## Cut gear from Legendary Monsters and Species (#643)

Their weapons, armour and shields are cut by the gear rule. Each verb they carried is ruled here: built as one Tinkers
modifier with a boss drop as its input, or dropped because the pack already does it. Checked against Neo Tinkers'
own modifiers (`data/tconstruct/tinkering/modifiers/` in the jar) and the other families' verbs.

| Candidate | From | Ruling | Why |
| --- | --- | --- | --- |
| Thunderstrike | Axe of Lightning | **Built** (#765, `exile_tinkers:thunderstrike`, `ThunderstrikeModifier`): a fully charged melee hit calls a lightning bolt on the target, 10 s cooldown per wielder, the bolt spares its caller; one ability slot on a melee weapon at the Tinker Station, for the Cloud Golem's air rune and two copper ingots | No Tinkers modifier or other pack system calls lightning (Tinkers' Shock is damage in water, Conductive doubles fire damage); Cataclysm's Stormcall left with Cataclysm |
| Rime | The Great Frost, Frostbitten Shield | Drop | Tinkers' Freezing already freezes on hit and on counter; the Undergarden's froststeel is the pack's cold metal (#616) |
| Blink | Entity Warper, Chorus Blade | Drop | Tinkers' Warping (sling teleport) and the ender slime's teleporting are the blink verbs |
| Overgrowth | Mossy Hammer | Drop | Plant growth is farming's (bone meal, Botania); Tinkers' own Overgrowth is a different modifier of that name |
| Anchorfall | Monstrous Anchor | Drop | The warhammer's Smash is the slam, and Tinkers' Dragonfall is damage while airborne (zanite's Plunge was dropped for the same reason, DESIGN-CALLS aether 1) |
| Soul parry | Soul Great Sword | Drop | Parrying is a skill move (Defense's guard and shield-edge parry, Sharp's Riposte), not a modifier |
| Sand and chorus cannons | Legendary Monsters' cannons | Drop | Ranged weapons are the guns family's (CGS launcher, Iron's Arms) and Tinkers' bows |
| Reflecting, grapple | Species' kinetic core, hanger coil | Keep (built) | `datapacks/exile-progression/data/tconstruct/recipe/tools/modifiers/fauna/` |

## Wave 3 (consolidation)

Counts: 11 merges, 2 cuts, 1 fold; 13 recipes off, 13 retargeted to the survivor (`generators/gear/wave3_*.py`).

Merged (loser -> survivor; the loser's recipes are off and Tinkers casting gives the survivor by id):
- `tconstruct:steel_ingot`, `_nugget`, `_block` -> `alloyed:steel_*` (materials' canonical steel). Six Tinkers
  compaction and nugget smelting recipes off; five steel casting recipes give Alloyed's items.
- `tconstruct:copper_nugget` -> `create:copper_nugget` (more recipes); two compaction recipes off, nugget casts retargeted.
- `tconstruct:gold_bars` -> `quark:gold_bars` (quark's "one gold bars"); Tinkers' crafting recipe off, bar casting,
  bar melting and the scorched table use Quark's.
- `tconstruct:honey_fluid` and `honey_bucket` -> `create:honey` and `create:honey_bucket`; Tinkers melts honey into
  Create's fluid, the blood cake takes Create's bucket.
- `tconstruct:mud_bricks`, `_slab`, `_stairs` -> vanilla's (also vanilla's wave 3 request; nothing makes Tinkers').
- `apotheosis:ender_lead` -> `apothic_enchanting:ender_lead` (a legacy copy that no recipe makes).

Cut: `tconstruct:crafting_station` (a second crafting table; the crafting-table leggings modifier now takes a vanilla
crafting table) and `parcool:traceur_boots` (Ian: all armor is Tinkers; Tinkers boots with Feather Falling). Folded:
`parcool:hook` (the grappling hook takes four iron ingots, two nuggets and string directly).

Kept, each one checked:
- Cobalt (`tconstruct:cobalt_*` against ChemLib's): Tinkers survives, because the smeltery makes the metal and Tinkers
  has the whole family (ore, raw, ingot, nugget, block, shard, reinforcement). Request below.
- Netherite nugget: Tinkers' survives (smeltery metal). Request to decor below.
- Spider head: Tinkers has the whole head family, and the heads are slime-skull materials. Request to quark below.
- Beetroot soup, mushroom stew and rabbit stew fluids: they do a different job, the stew as a fluid for smeltery melting
  and bowl casting.
- Infused dragon's breath: CEI's is the fluid form of Apothic's item (1:1 filling and emptying), so this is one item
  in two states.
- Music discs and smithing templates: different songs and different patterns.
- Clear item frame (dead end): a placeable decor frame, not an intermediate.
- Chains:
  - God-fused pearl: a rarity loot material.
  - Sigil of socketing: the sigil is the item the player uses.
  - Ender leads (flimsy, infusion, ender lead): the infusion is the enchanting verb.
  - Morphine: usable on its own, and hook 11 moves it to Core.
  - Blazing bone: casting is the smeltery verb.
  - Diamond, manyullyn and netherite item frames: decor end items.
  - Jeweled apple: edible.
  - Magma bottle: the damaging station's product.

Ian's sweep:
- Every mod's tools, weapons and armor are cut to Tinkers. The last gear verdict, `parcool:traceur_boots`, is cut;
  `parcool:traceur_gloves` stays (a hands Curios, no Tinkers piece does that job).
- `twilightforest:stronghold_shield` is the knight stronghold's barrier block, not a shield item, so it needs no merge.
- Horse and wolf armor stay as loot (R12).
- Every kept mod metal has a Tinkers row or a hook. Ledger rows exist for the Materials-tab metals, cast iron, lead,
  bronze and steel. Brass, bellbronze, verdigris, scorchsteel, starsteel, adamant, duratium and Enderite are hook
  2; Hushed and Displace are hook 2's traits; Withering is hook 4. The new `mechanic:tconstruct:mod_metals` row covers zinc, andesite alloy,
  tin, wrought iron, nethersteel, pyrium, nickel, aluminum, invar, sky steel, biosteel, energite, prometheum,
  titanium, titanium alloy, tungsten and iridium.
- Merged metals ride on their survivor. Cut metals (mithril, obdurium, the Creating Space alloys, sky bronze,
  knightslime, soulsteel) have no source left.
- Not metals for tools: ChemLib's reactive or hidden elements, graphite, rubber, plastic and silicon.

Requests (wave 3):
- **materials**: point Almost Unified at `tconstruct:cobalt_*` for cobalt and merge `chemlib:cobalt_ingot`,
  `_nugget` and `_metal_block` into them. Confirm `alloyed:steel_*` and `create:copper_nugget` as the survivors gear
  used. Point netherite nuggets at `tconstruct:netherite_nugget`. Materials owns these tags, so if it keeps ChemLib's
  cobalt, gear's cobalt rows flip to merges.
- **decor**: merge `createdeco:netherite_nugget` into `tconstruct:netherite_nugget`.
- **quark**: merge `supplementaries:spider_head` into `tconstruct:spider_head`.

`check_holes.py --family gear` leaves 4 lines, all false positives, because the checker reads ids in a result as items:
- the `tconstruct:pig_iron` material id;
- the `tconstruct:lure` and `tconstruct:crafting_table` modifier ids;
- the gold-bar melting's `c:molten_gold` fluid-tag output.

9. **Crafting station (wave 3).** Options: keep it (it shows nearby chests) or cut it as a second crafting table.
   Applied: cut.
10. **Cobalt survivor (wave 3).** Options: Tinkers' (the smeltery family) or ChemLib's (materials' earlier canonical
    form). Applied on gear's side: Tinkers', with the request above.

## Wave 3b (frameworks)

- Potion: `tconstruct:potion` and `tconstruct:potion_bucket` merge into `create:potion`. The bottle, splash, lingering,
  tipped-arrow and tipping casts already take `#c:potion`, and Tinkers' 10 entity-melting recipes now pour
  `create:potion`. Unverified: that Create's potion fluid takes the potion from the recipe's `nbt` field. If it doesn't,
  those melts give an empty potion and should go back to `tconstruct:potion`.
- Cast iron follows the pig iron rename: the `tconstruct:molten_pig_iron_*` row records that once hook 2 renames pig
  iron to cast iron, that fluid becomes the one molten cast iron. Frameworks then adds it to `c:molten_cast_iron`,
  Big Cannons' fluid merges into it, and gear's cast iron recipes switch to it. Until then they pour
  `createbigcannons:molten_cast_iron`.
- The four yeti armor recycling recipes (alpha yeti fur is cut) are now off in `generators/gear/wave3b.py` as well.
- Not done: the frameworks request for fan dyeing and splashing of Tinkers clear stained glass. Those recipes are Create
  recipe types, so they need a namespace gear owns or create-core.
- `check_holes.py --family gear` now reports 22 lines, all false positives:
  - 18 come from the 10 entity-melting files: entity-type tags such as `#c:frogs` read as item tags, and the fluid id
    `create:potion` and potion id `tconstruct:_levitation` read as items.
  - The other 4 are the lines explained in Wave 3.
- Integration (wave 3b): the entity-melting overrides that poured create:potion are removed, so Tinkers' originals (tag c:potion with Tinkers' potion data) are back. The override kept Tinkers' 'nbt' field on a Create fluid, which would have given empty or broken potions. Revisit when the potion merge is tested in game. Remove them from wave3b.py.

## Pillars pass (2026-12-01, #1403)

Look-alikes and dead ends in the Move and Fight pillars, read from the jars. Nothing was booted.

- **Grappling hooks: two, both kept, and a call for Ian.** ParCool's hook (this family) and Critters and Companions'
  (fauna) are the same job at root, a hooked line to swing and haul on. Neither is spare: Core gates ParCool's
  `grapple` action at Agility 60 and pays 10 Agility XP for it (`ParCoolGate`, `act_xp/parcool.json`, hook 10), and
  scales the Critters hook's reach by Agility from level 1 (`GrappleReachMixin`, #824). ParCool's does more (steer,
  haul in, pay out, wrap corners, let go with a boost); the Critters hook throws, holds and pulls. Both rows now carry
  their verb. Merging either way needs a Core change and takes away something a player would notice, so it was not
  applied.
- **Dragon scale: Mystical Agradditions' merged into Tinkers'** (nature's row). Tinkers' drops when an explosion
  hurts the dragon (`drop_dragon_Scales`, on by default); the other dropped eight on its death and fed one recipe, the
  dragon egg crux, which now takes Tinkers' scale by ingredient swap.
- **Found: the wing membrane's dragon-scale copy cannot be crafted.** `tconstruct:tools/building/elytra_copying`
  (Exile Tinkers' override, #936) is an item part recipe on the material `tconstruct:dragon_scale`, and the only
  recipe that makes a dragon scale count as that material, `tconstruct:tools/materials/dragon_scale`, is removed in
  `recipe_rules/progression/tconstruct.json`. `ItemPartRecipe.matches` needs that material recipe. Not fixed here.
- **Infused dragon's breath: one thing in two states, kept** (checked again). Apothic's bottle and Create: Enchantment
  Industry's fluid convert at 250 mB a bottle; the bottle's row has its verb.
- **Soup and stew fluids: kept, and they do not meet.** Tinkers' casts take `#c:beetroot_soup`, `#c:mushroom_stew`
  and `#c:rabbit_stew`, which hold only Tinkers' fluids; Delightful Creators' soups are in no `c:` tag, and its spout
  recipes name its own fluid. The two also disagree on a bowl: 250 mB at the casting table, 333 mB at the spout and in
  Core's beverages table. Tinkers' rabbit stew fluid has no source at all. Sharing the tags is the fix, but only with
  the bowl made one size, or draining a bowl (333) and casting it (250) makes food from nothing.
- **Same name, different thing:** the excavator (Tinkers' tool digs three by three; IE's is the multiblock that
  works a mineral vein) and ichor (Tinkers' ichor slime; Species' youth-potion base).
- **Clear item frame:** not a dead end, a placed frame that turns invisible while it holds an item; its row says so.
- `immersiveengineering:molten_uranium` is not a thing: only a stray line in IE's own lang file. IE registers no such
  fluid, block or item, so it needs no row. Tinkers' molten uranium is the pack's.

## Loose ends: one soup, and the wing membrane copy (2026-12-01, #1623, #1624)

Read from the jars and the index. Nothing was booted.

- **Soup and stew fluids are one soup now, at one bowl, 333 mB.** The data pack adds Delightful Creators' fluids to
  `#c:beetroot_soup`, `#c:mushroom_stew` and `#c:rabbit_stew` (Tinkers' jar already puts its own there), and its three
  spout recipes take the tag instead of their own fluid id. Every place a bowl becomes fluid or fluid a bowl is 333:
  the spout (Delightful Creators' `filling`), the item drain (Exile Core's `beverage/emptying`, which pours Delightful
  Creators' fluid and already was 333), Tinkers' bowl casts (were 250) and Mantle's bowl on a tank, both ways
  (`mantle/fluid_transfer/*_fill` and `*_empty`, were 250; the first read missed these six). Tinkers' sip of soup
  (`tinkering/fluid_effects`, slurping and spilling) is 67 mB, a fifth of a bowl as its 50 was of 250, so a drained
  bowl never feeds more as a drink than it did as a bowl.
- **Which fluid a tag makes.** Where Tinkers writes a fluid by tag (melting beetroot and mushrooms, a bowl emptied
  into a tank) Mantle picks by `tagPreferences` (`mantle-server.toml`, default order, `tconstruct` listed and
  `delightfulcreators` not), so those stay Tinkers' fluid; the mixer and the item drain make Delightful Creators'.
  Either fills a bowl anywhere. Tinkers' rabbit stew had a source after all, a bowl emptied into a tank; nothing melts
  into it, and the mixer's rabbit stew now casts the same.
- **Left as they were:** Tinkers' melting yields (50 mB a beetroot, 125 mB a mushroom), so a bowl from the melter
  takes seven beetroots or three mushrooms where it took five and two; Moonlight's soft-fluid soups (a jar's bowl; its
  only NeoForge twin is Inspirations', which the pack does not have); and Mantle's tank tooltip, which still counts a
  bowl as 250 mB and a sip as 50 (a client asset, `assets/mantle/mantle/fluid_tooltips/soup.json`).
- **The wing membrane is copied at the grand assembly table.** `tconstruct:tools/building/elytra_copying` (Exile
  Tinkers' override) is now a ring-6 `exile_core:shaped` recipe, the pack's grid for an Act 8 piece: 32 dragon scales
  round one wing membrane give two, Tinkers' own price. The part-builder recipe
  could not be made for two reasons: `ItemPartRecipe.matches` needs a `tconstruct:material` recipe for the item in the
  slot and the only one is removed with the material, and the part builder's pattern slot takes only
  `#tconstruct:patterns`, where the elytra sits (`patterns/reusable`) and the membrane does not. Keeping the material
  recipe was not the fix: dragon scale is craftable with maille and arrow head stats, and the part builder's maille,
  arrow head and repair kit recipes are live, so two scales would have made dragonborn maille again (the ledger cuts
  the material for the modifier).
- **Five beetroots or two mushrooms still melt to a bowl.** With the bowl at 333 mB, Tinkers' melting yields are 67 mB a
  beetroot and 167 mB a mushroom (they were 50 and 125 for a 250 mB bowl); `smeltery/melting/slime/{beetroot_soup,
  mushroom_stew}` in the data pack.

## Cut gear ideas from the weave pass: each built or declined (#623, 2026-12-13)

The weave pass (2026-11-29) asked gear for Tinkers materials and modifiers to carry the cut gear's ideas. The ask was
lean: a few, each with a verb of its own. Each item is ruled here. No new Tinkers material came of it: the pack has
60, and none of these drops does a job one of them doesn't. Agent defaults under README rule 10; Ian may overrule.
The three recipes written today are data only and not compiled.

| Item | From | Ruling | Where, or why not |
| --- | --- | --- | --- |
| Heavyweight | Alex's Caves | **Built** (#347) | Wrecking: with a chain on a melee tool, a full hit shoves harder and a wall hurts (`WreckingModifier`) |
| Shadow silk | Alex's Caves | **Built** (#347) | Shrouded: two on armour hide you from mobs in the dark (`Shrouded`) |
| Corrodent teeth | Alex's Caves | **Built** (#347) | Burrowing: three on a bow or crossbow, its arrows bore five blocks (`BurrowingModifier`) |
| Tough hide | Alex's Caves | **Built** (today) | No new material: one hide is a rawhide binding's worth at the part builder (`exile_tinkers` `recipe/tools/materials/rawhide_tough_hide.json`). It had no other use |
| Sweet tooth | Alex's Caves | **Built** (today) | No new modifier: a tooth for Tinkers' Sharpness, worth three plain teeth (`tconstruct/recipe/tools/modifiers/fauna/sharpness_sweet_tooth.json`). The Sack of Sating's feeding is the backpack's feeding upgrade |
| Heart of iron | Alex's Caves | **Declined** as a material; given a use (today) | Magnets are nickel's (#1386), so no Polarity trait. Eight iron ingots round it make eight magnets at the workbench (`tfmg/recipe/crafting/materials/magnet_heart_of_iron.json`), the Act 3 magnet without a neodymium ingot each |
| Scarlet and azure neodymium | Alex's Caves | **Declined** | Ian, 2026-12-11: nickel owns magnets, and neodymium keeps Alex's Caves' own polarity. Seeking and Repelling would be a second magnet verb |
| Tectonic shard | Alex's Caves | **Declined** | Extinction was the spear's own verb and left with the spear; the shard keeps the Tremorzilla egg |
| Heavy bone | Alex's Caves | **Declined** | A stun on a heavy hit is the warhammer's Smash; the bone keeps bone meal and the ominous catalyst |
| Telecore | Alex's Caves | **Declined** | It already makes tesla bulbs and holocoders |
| Pure darkness | Alex's Caves | **Declined** | Shadow flight is flight before Act 9, whose metal is aluminium; it keeps shadow silk and the darkened apple |
| Modifier ideas in the cut rows of `depths.csv` | Alex's Caves | **Declined**, beyond the three built | Each cut row names its replacement; the verbs worth keeping are the three above |
| Hazmat set | Alex's Caves | **Built** (#828) | Lead Lining (`LeadLining`), reading Core's shielding hook |
| Ghasted, Gravity, Outreach, Photosynthesis, Wax Wings, Antidote, Traveler | Dungeons and Taverns | **Declined**, all seven | Enchantments are hidden and their books are plain books. None is rebuilt as a modifier: reach is Tinkers' Reach, poison immunity is the Antidote Vessel and the Chrysocolla gem's ward, gravity is Terra Curio's Gravity Globe, wings are Exile Tinkers' wings, and the rest have no verb the pack lacks. The jar was not re-read for this ruling |
| Kinetic core | Species | **Built** | Tinkers' Reflecting on a shield takes two with broken links (`tconstruct/recipe/tools/modifiers/fauna/reflecting_kinetic_core.json`) |
| Werefang | Species | **Declined** | Quick Charge stays Tinkers' own recipe (fauna.md); werefang keeps bone meal, cranktraps and wicked treats |
| Spectralibur | Species | **Built** | The Spectralibur ability on a Tinkers sword banks souls (`modifier/Spectralibur`) |
| Iron's Arms hats | Iron's Arms | **Built** (#494) | Bandolier (the cowboy hat) and Opening Shot (the tricorne), helmet modifiers (`modifier/GunHats`) |
| Trumpet and lute | Immersive Melodies | **Settled** on #576 | The Bard's Brass horn and lute are Exile Tinkers builds; Immersive Melodies' eleven stay pastime instruments (pastimes.md) |

## The remaining Tinkers tools and modifiers (#935, 2026-12-13)

The umbrella's five items, each built or settled. Agent defaults under README rule 10; Ian may overrule.

| Item | Ruling | Where, or why |
| --- | --- | --- |
| Respirator | **Built** (2026-12-13, not compiled) | `exile_tinkers:respirator`: wool, two charcoal and leather set a filter in a Tinkers helmet at the worktable (one upgrade slot). The helmet then counts as `#exile_core:respirators` through Core's shielding hook, as lead lining does (`modifier/Respirator`, `RespiratorGameTest`). Only the helmet counts. Its icon is owed. CBC's gas mask stays until the modifier is seen to keep out CBC's own gas (vehicles.csv) |
| Magnet boots | **Built** (#2647) | The Anchor on Tinkers boots (`modifier/AnchorBoots`), Cosmonautics' copper anchor boots' verb |
| Magic foci | **Built** (#1123, cb0d2662) | A school's wand and staff are any Tinkers focus with its crystal (`exile_tinkers:focus_crystal`) |
| Drill | **Settled, not built** | The sledge hammer is the drill (`create_sa:portable_drill` is cut to it). A pneumatic drill modifier would differ from the sledge only by speed (rule 2) |
| Bee-proof | **Built** (2026-12-13, not compiled) | `exile_tinkers:bee_proof`: three silk wisps and beeswax mesh a Tinkers armour piece at the worktable (one upgrade slot). Complicated Bees 3.6.2 spares a player a queen's effects only in all four of its own apiarist pieces (`BeeEffect.hasApiaristArmorEquipped`, read from its source), so a suit is all four pieces meshed; `mixin/BeeProofMixin` answers that test (`modifier/BeeProof`, `BeeProofGameTest`). Its icon is owed |
