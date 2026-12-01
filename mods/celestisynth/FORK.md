# Celestisynth, NeoForge 1.21.1 port

**Upstream:** Celestisynth by The Celestial Workshop (AquTheSeal, Meme Man, UnanimousVoid),
https://github.com/AquexTheSeal/Celestisynth (served as `AquPalooza/Celestisynth`), branch `forge-1.20.1` at
`d1d6103e` ("1.3.4 patch"), the last commit before the licence change. Forge 47 on Minecraft 1.20.1, Parchment
mappings, GeckoLib 4.4, playerAnimator 1.0.2, CapabilitySyncer.

**Licence:** MIT (`LICENSE`, upstream's, kept as is). Every release through 1.3.4 shipped as MIT (the jar's
`mods.toml`, `gradle.properties` `mod_license`, the repo `LICENSE`). On 2026-08-30 upstream changed `LICENSE` to
"The Celestial Workshop License" (all rights reserved; commit `ab4f16a0`). That change does not reach code and assets
already released under MIT; this port is of the tree before it. Credit stays in `neoforge.mods.toml`. Ian decided on
2026-12-01 to port now and ask the authors (aqupalooza on Discord) in parallel (#1453).

**What this is:** a NeoForge-only port for Exilecraft that leaves out what the pack cuts
(`docs/progression/families/celestial.md`). Mod id `celestisynth`, package `org.thecelestialworkshop.celestisynth` and
every kept registry id stay upstream's.

## How it was ported

- **Build.** One ModDevGradle project in the house pattern of `mods/clay-soldiers`: ModDevGradle 2.0.148, Java 21,
  NeoForge 21.1.267, Parchment 2024.11.17, GeckoLib 4.9.5 and playerAnimator 2.0.4+1.21.1 (the pack's pins, from
  Modrinth's maven). `build` copies the jar to `dist/celestisynth.jar`; the root `./gradlew buildMods` builds it and
  `pack/tools/export.sh` collects it. Build it alone with `cd mods/celestisynth && ../../gradlew build`.
- **Mechanical rewrites** first (`net.minecraftforge` to NeoForge packages, `ResourceLocation` factories, GeckoLib's
  `core` packages folded in, `RegistryObject` to `DeferredHolder`/`DeferredItem`), then the Java by hand.
- **CapabilitySyncer is gone.** The entity capability (frostbound, true invisibility, phantom tag, quasar imbue) is a
  NeoForge data attachment, `CSEntityCapabilityProvider.STATE`, saved with the entity and synced to trackers by the
  `celestisynth:entity_state` payload. `get(entity)` creates it (writers); `existing(entity)` only reads, so the
  per-tick listener doesn't attach state to every mob.
- **Network.** Forge's `SimpleChannel` packets became `CustomPacketPayload` records with stream codecs, registered in
  `CSNetworkManager.registerPayloads`. Their class names and constructor arguments are upstream's (upstream's `c2s` and
  `s2c` folders are swapped; kept as is). Client handlers live in `client/network/CSClientPayloads`, so a dedicated
  server never loads client classes.
- **Custom registries became tables.** Upstream registered player animations (`CSPlayerAnimations`) and slash visuals
  (`CSVisualTypes`) in custom registries nothing else adds to. They are fixed tables with `byId`/`byName` lookups;
  `get()` on the entries keeps upstream's call sites.
- **Player animations** moved from `assets/celestisynth/player_animation/` to `player_animations/`, the folder
  playerAnimator 2.x (and Better Combat 2.4) read, so any mod can play them as `celestisynth:cs_*` (#1456, #1457).
- **Celestial rarity** is an enum extension of vanilla `Rarity` (`META-INF/enumextensions.json`,
  `CSRarityProxies.CELESTIAL`, kept out of `CSRarityTypes` so `Rarity`'s static init doesn't loop). The celestial tier is a NeoForge `SimpleTier` that mines what netherite mines.
- **Item NBT** (the weapon controller tag and flags) lives in `minecraft:custom_data` through `util/StackTags`;
  every edit writes back to the stack.
- **Datagen is not ported.** Its 1.20.1 output was merged into `src/main/resources` and converted to 1.21: `recipe/`,
  `loot_table/`, `tags/item`, `tags/entity_type`, `neoforge/biome_modifier` (type `neoforge:add_features`, `#c:`
  biome tags), `neoforge/structure_modifier`, recipe results as `{"id": ...}`, `looting_enchant` as
  `enchanted_count_increase`, silk-touch predicates as item sub-predicates.
- **Brewing** (starstruck scrap and feather) registers through `RegisterBrewingRecipesEvent`; spawn placement through
  `RegisterSpawnPlacementsEvent`; the Keres overlay is a `LayeredDraw.Layer` registered with `RegisterGuiLayersEvent`.

## Behaviour changed or approximated

- **Rainfall Serenity:** multishot is data-driven in 1.21, so upstream's `release()` and its `BowItemMixin` are gone;
  `BowItem#shoot` fires the extra arrows through `customArrow`, still Rainfall arrows (3 at Multishot I, spread about
  10° instead of 15°). Its Iron's Spells and Apotheosis attribute bonuses are gone. Allowed enchantments go through
  `supportsEnchantment`/`isPrimaryItemFor`, keeping upstream's Piercing exclusions.
- **Rainfall arrows:** `setPierceLevel` is private in 1.21, so `RainfallArrow` keeps its own synced pierce level.
  `AbstractArrowMixin` keeps them flying after a block (1.21 deflects arrows). Upstream's redirect also dropped
  `setDeltaMovement` for every other arrow after a blocked hit; the port applies it to Rainfall arrows only.
- **Ability damage** adds Sharpness through `util/EnchantLevels`, the same as 1.20's untyped damage bonus.
- **Veilguard** melee runs 1.21's enchantment damage and post-attack effects (fire aspect included).
- **Star Monolith and Rainfall Turret** breathe underwater through `minecraft:can_breathe_under_water`
  (`canBreatheUnderwater` is final in 1.21). The debugger's Apocalyptic-rune right-click is gone with the debugger.
- **Client:** item renderers register through `RegisterClientExtensionsEvent` (`api/item/CSGeoItemClient`), so
  `ItemMixin` is gone; `RarityMixin` is replaced by the enum extension, whose style still cycles the celestial name
  colour. `InventoryScreenMixin` injects at the head of `keyPressed` (1.21.1's inventory screen declares its own).
  Better Combat swing particles and `ItemInHandLayerMixin` are gone. `RecipeManagerAccessor` (unused) is gone.

## Left out (the pack's cuts, `docs/progression/families/celestial.md`)

- The Starlit Factory and the old Celestial Workbench: blocks, block entities, renderers, models, menu, screen,
  recipe type and the eight weapon recipes. The weapons are built as Tinkers prefabs instead (#1454); until that
  lands they have no recipe.
- Solar crystal and lunar stone armour (items, materials, textures, recipes).
- The Pulsation enchantment, its particle and damage type.
- The Celestial Genesis spellbook and the Iron's Spells, Curios, JEI, Apotheosis and Better Combat integration code
  (Better Combat's `weapon_attributes` data stays; it is data only).
- The scrapped Tempest boss and the debugger item; the celestial netherite ingot (merged into supernal netherite).
- Upstream's advancements and its chest-loot injection (global loot modifier); act loot comes from #1455.

## Checked, and not yet checked

- **Checked (2026-12-01):** the GameTest server boots with every mixin applied, and `gametest/PortGameTest` passes:
  the eight weapons carry the celestial rarity, the converted recipes and loot tables load, the entity-state
  attachment stores and reads, and the Traverser spawns and ticks. Run it with
  `cd mods/celestisynth && ../../gradlew runGameTestServer` (through the game slot).
- **Not yet:** a dev-client look at each weapon's skills and animations, the client mixins, and the world features
  (craters, wintereis spikes, zephyr deposits) in a fresh world. That is #1453's remaining step.
