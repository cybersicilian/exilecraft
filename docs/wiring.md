# Roster wiring

How each third-party mod on the roster (PR #64, NeoForge 1.21.1) feeds Exile Core, so every action trains one core skill
(and any distinct niche skill that shares it, [skills-niche.md](progression/skills-niche.md)) and nothing is done two ways. Data lives in `mods/exile-core/src/main/resources/data/exile_core/`; event glue in
`com.cybersicilian.exile_core.compat`, one class per mod, each loaded only when `ModList.get().isLoaded(id)`.

Tables:
- `exile/skill_xp/<mod>.json`: XP for breaking blocks. Ids beat tags; tags beat `"fallback": true` tags (`#c:ores`,
  `#c:stones` in `common.json`). Blocks with an `age` property pay only when fully grown. A `"skill"` may be a list
  (`["foraging", "alchemy"]`): each skill named gets the whole award. The same holds in `exile/act_xp`.
- `exile/act_xp/<mod>.json`: XP for acts that aren't a block (a cast, a hunt, a breeding). Core's own acts
  (`exile_core:hunt`, `breed`, `shear`, `mend`, `horn`, `charge`, `enchant`) are fired by `event/SkillActs` (#548).
  Niche skills' acts (`exile_core:fall`, `eat`, `pet`, `dig`, `swim`, ... 70 in all, training 68 of the 76) are fired
  by `event/NicheActs` (events) and `event/NicheTicks` (once a second: distances, darkness, storms, hunger) and paid
  from `act_xp/niche.json`. Core systems credit theirs through `NicheActs.credit` at their own success point
  (Bravery's `brave_hit`, `skills/Bravery`; pickpocketing's `pickpocket` and `plant`, #1430; landfill, clay forming, kilns, the home rescan's
  `house/HomeCollections`, Talk, quick stack); Curios supplies worn accessories (`NicheActs.provideWornAccessory`).
  `event/NicheMakes` covers making, reading and trading (stonecutter, loom, smoker and other menus through
  `mixin/CraftedByActMixin`; dye crafts; books, with `NicheMakes.firstTime` for "never before" lists; piglin barters,
  `mixin/PiglinBarterMixin`; keg and barrel batches via `Vessels.batchDone`'s act). `event/NicheMods` covers other
  mods with no compile dependency (#1000): Lootr's looted stat, `#exile_core:hats` on the head or Curios head slot,
  GraveStone graves (`#exile_core:niche/graves`), Lili's Pottery glaze, and entry points that `@Pseudo` mixins
  (`MelodyPlayMixin`, `CreateTrainStopMixin`), Exile Commons' `ExposureSurveys` and Exile Legends'
  `RoadsManager.arrive` call. Programming keeps who wrote each CC: Tweaked program in
  `compat/computercraft/ProgramAuthors` (saved data; `mixin/compat/computercraft/FsApiMixin` on `fs.open`, `move` and
  `copy`). Other mods credit through it too (#1008): Exile Tinkers' bench salvage (`exile_tinkers:salvage`, Salvage,
  a `Plan.act()`), Exile Commons' `Payroll.payday` (`exile_commons:paid_wage`, the employer's Middle Management) and
  `world/NightWatch` (`exile_commons:night_watch`, Watchkeeping on a town's walls and roofs at night; and
  `exile_commons:spot_raid` from `NightWatch.raidSeen`, which Legends' `RaidManager.start` calls at the muster, for
  everyone on watch within 96 blocks, #3017), and `world/Overhearing` (`exile_commons:eavesdrop`, Gossip for standing
  within 8 blocks of two townsfolk talking, once a day per townsperson, #3017). The sort stud
  (`inventory/InventorySort`) pays Tidying's `exile_core:tidy` when it moves anything, rationed with Quick Stack's,
  and `implant/Implants.used` pays Cybernetics' `exile_core:implant_use` on the next second (rationed to 30 s); CelesTech
  marks it whenever its body energy is spent on an implant effect (`mixin/compat/celestech/ImplantUseMixin` on
  `EnergiaCuerpo.gastar`, #3017). `event/NicheTicks`
  pays Getting Lost (`exile_core:get_lost`) by distance off every map carried (`skills/ChartPerks.lost`: no carried
  filled map has the pixel underfoot drawn, #3014), and `NicheActs.campOut` Bushcraft (`exile_core:camp_out`) for a
  night slept on a `#exile_core:bedrolls` block (Let's Do Camping's sleeping bags) 64+ blocks from any found home
  (`HouseData.homeNear`) or town (`ExileServices.townsNear`, installed by Commons' `world/NightWatch`, #3015).
  Property (`exile_core:property`, #3016): `house/BedBuilders` (saved data) keeps the character who placed each bed,
  as the house's builder, until it is broken; Commons' `FolkDay` calls `BedBuilders.movedIn` when a townsperson takes
  a bed, which pays the builder if they are awake, once a day per tenant.
  `event/CrimeActs` names the five crime acts that need no law (#1501, `act_xp/crime.json`) and `crime/` fires them
  and their unlocks and perks: `loot_body` (`crime/Looting`: a
  `#exile_core:niche/searchable` kill, a boss or a raider kept until searched, then a held sneak-use by it; it rolls
  Pickpocketing's pockets table), `plunder` and `grave_rob` (`crime/Stores`: goods carried off from a container in a
  `#exile_core:niche/hostile_camps` or `niche/crypts` structure, judged when its menu closes, once per container per
  player; Weigh the Hoard on a left click, Strongbox through `compat/CarryOnCompat`, the store bonuses through
  `skills/ChestFinds`; a robbed grave's dead in `crime/Graves`), `arson` (`crime/Arson`: a fire set in a hostile camp,
  or in a room `CrimeAccess.ownerOf` gives someone else, which reports `ARSON`) and `bounty` (Legends'
  `RaidManager.onDeath`, the kill that drops a raid leader's trophy). Legends feeds Core through
  `CrimeActs.provideLeaderCamps` and `provideRaiders`, and asks `CrimeActs.pinned` before a leader escapes (No
  Escape).
- `tags/item/weapons/{blades,blunt,polearms}.json` (all train Warrior; the kind picks Warrior's moves),
  `tags/item/weapons/guns.json` (shots with one in hand train Gunnery), `tags/entity_type/projectiles/thrown.json`
  (Throwing) and `projectiles/guns.json` (rounds, Gunnery): combat class. Modded entries are `required: false`, so a
  missing mod never breaks a tag.
- `exile/skills/<skill>.json`: a skill's table (core: edited by hand, `gen_skills_30.py` retired in #2803; the 76 niche skills, area
  `odd`: `tools/skills/gen_skills_niche.py` from docs/progression/skills-niche*.md). A file whose skill id is new
  registers that skill, so a niche skill is data only (#548).
- `exile/furniture/<mod>.json` and `tags/block/work_blocks.json`: the room scanner. Mod rows use block ids, not tags,
  so a value never depends on file load order.
- `exile/machine_xp/<mod>.json`: Engineering. `build` pays a player for placing the machine (once per position, the
  first of each kind x5); `first_run` pays its owner once per recipe, x5 (`SkillRules.FIRST_MULTIPLIER`). Rules in
  `EngineeringLedger` (exile-rules, tested).

| Mod (id) | Core system | How | Status |
|---|---|---|---|
| Create (`create`) | Mining (zinc), Engineering (machines), furniture (seats, toolboxes, schematic table) | data: `skill_xp/create.json`, `machine_xp/create.json`, `furniture/create.json`; event: `MachineBuilding` via `CreateCompat` | Building done. Engineering 60's diagnose: a held wrench counts as goggles (`Diagnose`, #1267). Field Repair (30) and Overclock (50) on Create's pops: `mixin/compat/create` records every over-speed or conflict pop in `CreateBreaks`; `MachineWrench` wrenches one back (repair XP once per spot) and marks one overclocked block per player (#1274). Percussive Maintenance's thump (`Thump`, act `exile_core:thump`) puts one back by chance (#1275); its unlocks and Wrench Monkey branch are read by `Thump` and `CreateBreaks` (Sweet Spot sparks on `Diagnose`'s once-a-second tick, Kick Start and Jiggle the Handle in `KineticStressMixin`, Fixed It through the over-speed exemption, #1280). First runs (#81): every processing recipe rolled while a Create machine ticks pays its owner's first run (`SmartTickerMixin` marks the machine, `ProcessingOutputMixin` reports to `MachineRuns`): press, mixer, millstone, crushing wheels (via the controller's wheel), fan, spout, deployer. The mechanical crafter pays its first run of each recipe (`CrafterFirstRunMixin`, the matched recipe holder in `RecipeGridHandler`'s assemble lambdas). Recipe-less machines pay one first run under `exile_core:first_run/<ns>/<block>` the first time they work (`MachineRuns.worked`, #1378): arm's first drop-off, blaze burner's first fuel, large water wheel first turned by water, steam engine's shaft first turning, schematicannon's first shot |
| Exile Core wiring (`exile_core:wire_bundle`; Ender IO until 30 Nov 2026, #1230) | Engineering (placing a wire tile), the energy wires | data: `machine_xp/exile_core_wiring.json`, `recipe/wiring/*`; code: `wiring/` (one block, four colours, facades, wrench) | Wires and facades done (GameTests); see docs/wiring-conduits.md. Client check open |
| CC: Tweaked (`computercraft`) | Engineering (building computers, turtles, modems, relays, printers, drives, speakers), redstone on electricity, tool turtles on Tinkers tools | data: `machine_xp/computercraft.json`; computers, turtles and the relay in `tags/block/needs_power.json`; the turtle tool tags are in the exile-progression data pack. Code: `mixin/compat/computercraft/TurtleToolDamageMixin` (a turtle hits with its tool's damage) | Done (#534); in-game check is the client playtest |
| Create deployers, AE2 planes (fake players) | none | `ExileXp.award` returns 0 for a `FakePlayer` | Done |
| AE2 (`ae2`) | Engineering (network, CPU, spatial, quantum), Mining (certus clusters) | data: `machine_xp/ae2.json`, `skill_xp/ae2.json`; event: `Ae2Compat` | Building done. Inscriber and charger first runs: `mixin/compat/ae2/InscriberFirstRunMixin`, `ChargerFirstRunMixin` via `MachineRuns` (#81). Assemblers and autocrafting train nothing, by design |
| Oritech fork (`oritech`) | Engineering (controllers, cores, addons, reactor, accelerator), Mining (nickel, uranium, platinum) | data: `machine_xp/oritech.json`, `skill_xp/oritech.json`; event: `OritechCompat` | Building done. First runs: `mixin/compat/oritech/OritechFirstRunMixin` on `MachineBlockEntity.craftItem` via `MachineRuns` (#81), so the fork still builds without Core. Particle accelerator: first run of each collision recipe (`AcceleratorFirstRunMixin`); particle collector (first hit) and reactor controller (first power) pay one first run each (`OritechFirstWorkMixin`, #1378) |
| Neo Tinkers' (`tconstruct`) | Warrior, Throwing, Archery; workshop furniture | data: weapon tags, `projectiles/polearms` (thrown_tool), `furniture/tconstruct.json`; `TinkersCompat` is data only | Done. Smithing XP for forge and smeltery is Exile Tinkers' |
| Apotheosis (`apotheosis`), Apothic Enchanting | Resonance (no skill) | `XpBridge` in Core lets the bridge move XP while open; `ApotheosisCompat` warns without Exile Tinkers | Done: Exile Tinkers' `bridge/ResonanceCosts` lends levels from Resonance while a paid screen is open (#142) |
| Dynamic Trees (`dynamictrees`) | Logging | data: branches are in `#minecraft:logs` already; event: `DynamicTreesCompat` pays each further branch above the cut; feature `exile_core:species` (`SpeciesFeature`) grows one named species where a structure names a tree (Tinkers' slime and clay islands, #1305) or a mod's own feature placed one (the Undergarden's and the Twilight Forest's huge mushrooms, Dynamic Trees+ mushrooms, #1306) | Done |
| Farmer's Delight (`farmersdelight`) | Farming (crops via `#minecraft:crops`, wild crops, colonies), Warrior (knives via `#c:tools/knife`), kitchen furniture | data: `skill_xp/farmersdelight.json`, blades tag, `furniture/farmersdelight.json` | Done. Cooking XP for its stations is the food system's |
| Handcrafted (`handcrafted`) | Furniture | data: `furniture/handcrafted.json` (ids from its 1.21.x source) | Done |
| Macaw's Furniture (`mcwfurnitures`) | Furniture, only pieces Handcrafted lacks | data: `furniture/mcwfurnitures.json` | Done; ids from lang keys, not source (ARR) |
| Create: Interiors (`interiors`) | Furniture | data: `furniture/interiors.json` | Done |
| Supplementaries (`supplementaries`) | Furniture (shelves, lamps, decor) | data: `furniture/supplementaries.json` | Done |
| Quark and other `c:` users | Furniture (`#c:bookshelves`, `#c:barrels/wooden`), work blocks (`#c:player_workstations/*`) | data: `furniture/common.json`, `work_blocks.json` | Done |
| Create: New Age (`create_new_age`) | Mining (thorium) | data: `skill_xp/create_new_age.json` (`#c:ores/thorium`) | Not in the pack (checked against the jar index, 2026-12-01); the table is inert |
| Iron's Spells (`irons_spellbooks`) | Mining (mithril); casting spells trains Channeling, summon spells Summoning, inscribing a spell into a book and writing a scroll at the scroll forge Arcana | data: `skill_xp/irons_spellbooks.json` (`#c:ores/mithril`), `act_xp/irons_spellbooks.json`; event: `compat/irons/IronsSpellcraft` (SpellOnCastEvent, InscribeSpellEvent); mixin: `mixin/compat/irons/ScrollForgeActMixin` (the result slot's take) | Casts, inscription and the scroll forge done (#99; `StationXpGameTest.scrollForgeTrainsArcana`); tag unverified; tuning a focus is the shard bath (#1123), which trains Arcana when it lands |
| Ars Nouveau (`ars_nouveau`) | Channeling (casting a spell, more per glyph); Arcana (apparatus, scribe's table, ritual brazier) | data: `act_xp/ars_nouveau.json`; event: `compat/ars/ArsSpellcraft` (SpellCastEvent) | Casts done (#99); the enchanting apparatus, scribe's table and ritual brazier train Arcana (`mixin/compat/ars`, #1030) |
| Botania (`botania`) | Arcana (mana pool, petal apothecary, runic altar, terra plate) | data: `act_xp/botania.json` keyed by recipe type; hook: `event/StationActs` via `mixin/RecipeCraftedActMixin` (vanilla `triggerRecipeCrafted`) | Done (#1030) |
| Neo Vitae (`neovitae`) | Arcana (the blood altar's craft, paid to the player tending it); Channeling (a sigil's syphon paid from the mana bar, by the R taken) | data: `act_xp/neovitae.json`; event: `compat/vitae/AltarActs` (AraVitaeCraftEvent.Crafting); `compat/vitae/SigilBodyBar` (via `mixin/compat/vitae/AnimaBodyBarMixin`) | Done (#1030, #99; `StationXpGameTest.aSigilOnTheBarTrainsChanneling`) |
| TFMG, other metal ores | Mining | data: `skill_xp/common.json` (`#c:ores/lead`, `/tin`, `/silver`, `/aluminum`), `#c:ores` fallback | Done by tag |
| Mowzie's, Incendium weapons | none yet | gear rule: converted or cut | TODO with the gear pass |
| Create Enchantment Industry, Create experience nuggets | Resonance | orbs never spawn and XP changes are cancelled | Done: CEI's experience fluid is Liquid Resonance (decision R10, `compat/resonance/LiquidResonance`); experience nuggets are cut in the ledger |
| ParCool (`parcool`) | Agility | `compat/movement/ParCoolGate` gates actions by level (#933) | Moves train Agility: `ParCoolTraining` pays each action's row in `act_xp/parcool.json` on `ParCoolActionEvent.Start.Post`, once per action per 5 s; toggles and holds have no row (#1377) |
| Looms, tanning, sewing (vanilla loom, any cloth or leather mod) | Tailoring (the loom moved from Construction) | act: `minecraft:loom` (`mixin/LoomResultMixin`), `exile_core:dye_vat` (`mixin/DyeVatMixin`), `exile_core:tan` (leather in `#exile_core:tanned` taken fresh off a drying rack, `food/campfire/DryingRackTakes`); recipe: `recipe_skills/tailoring.json` (barking a hide on the stump; Create milling, crushing and splashing wool, whose machine first run pays Tailoring through `compat/MachineBuilding.skillOf`) | Weaving, dyeing, tanning and Create's wool steps done (#829, #1188, #99; `LoomXpGameTest`, `MachineXpGameTest.aFirstRunTrainsTheRecipesSkill`). Sewing is the sewing table (`exile_core:sewing_table`, #1809): a tray station that owns every recipe whose result is in `#exile_core:sewn` (the ledger rows made at `exile:loom`, `tools/progression/sewn_tag.py`) and pays Tailoring by ingredient (`exile/stations/sewing_table.json`, `SewingTableGameTest`; written, not compiled) |
| Constructs and sentries (Summoning) | Summoning, only while commanded | act: `exile_core:minion_kill` (`event/SkillActs.onMinionKill`: a hostile killed by an owned mob in `#exile_core:minions`, with the weapon level gap on Summoning) | Kills pay, scaled by the level gap (#99); Modular Golems' marks, gates and metals: #629 |
| Carry On (`carryon`) | Construction gates what you can lift and pays a move of 8+ blocks | data: tags `exile:carry/light`, `/medium`, `/heavy` (Construction 1, 20, 40; untagged blocks by hardness, raised by the stacks they hold; rule in `CarryWeight`); event: `CarryOnCompat` cancels Carry On's lift `BreakEvent` when too heavy ("Too heavy: Construction 20") and keeps the pickup point in Carry On's carry data; `Carrying.moving` stops a lift or set-down counting as a break, a creative drop or a machine build; blacklist in `pack/config/carryon-common.toml` | Done (#298); in-game check is the client playtest |
