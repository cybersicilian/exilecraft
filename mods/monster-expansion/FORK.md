# Monster Expansion, NeoForge 1.21.1 port

**Upstream:** Monster Expansion by Saksolm (https://modrinth.com/mod/monster-expansion), textures by Cliosow. Forge
1.20.1. There is no public source: the baseline is the decompiled 1.20.1 jar, imported as is in `f2a365a2`.

**Licence:** All Rights Reserved. This port is private, for the Exilecraft pack only, and is never published or
redistributed on its own. Credit stays in `neoforge.mods.toml`. Package `net.saksolm.monsterexpansion`, mod id
`monsterexpansion` and every registry id stay upstream's, so data, recipes, structures and saved entities keep
their names.

## How it was ported

- **Build.** One ModDevGradle project copied from `mods/clay-soldiers`: ModDevGradle 2.0.148, Java 21, NeoForge
  21.1.267, Parchment (Mojang names). `build` copies the jar to `dist/monsterexpansion.jar` (git-ignored). Build it
  alone with `cd mods/monster-expansion && ../../gradlew build`. `build.gradle` passes `-Xmaxerrs 100000` to javac,
  left from the port; harmless.
- **Decompiled sources.** The code is the decompiler's output (4-space Vineflower style, 3-space indents), edited in
  place. The generated `entity/animations/*Animations.java` files compile unchanged and were not touched.
  Decompiler artefacts fixed: duplicate local `attackDefinition` in `RakothRollGoal` and `IgnathosChargeGoal`
  (renamed `attackDefinition2`), missing generic witnesses on `EntityType.Builder.of` and the behaviour-tree nodes.
- **Registries** are `DeferredRegister`/`DeferredHolder` (a holder is a `Holder`, so effects and attributes pass
  straight to 1.21's `Holder<MobEffect>`/`Holder<Attribute>` APIs). `ResourceLocation.fromNamespaceAndPath`/`parse`.
- **Networking.** Upstream's `SimpleChannel` became `CustomPacketPayload`s registered in
  `RegisterPayloadHandlersEvent` (`network/ModNetwork`). Every packet keeps its old encode/decode/handle methods:
  it implements `network/ModPacket` (whose `type()` looks the payload type up by class), the handler receives a
  `network/PacketContext` adapter over `IPayloadContext`, and payload ids are `monsterexpansion:<snake_case class
  name without "Packet">`. 34 payloads.
- **Capabilities.** Player state (stun, roll, action animator, weapon action state, quest data) lives in NeoForge
  data attachments saved under the old capability ids, exposed as `EntityCapability`s on the player; weapon and armour
  data are `ItemCapability`s computed from the datapack managers on lookup (`capabilities/ModCapabilities`). Call
  sites read `Optional.ofNullable(x.getCapability(ModCapabilities.X))` in place of `LazyOptional`. Quest data is
  copied on respawn (`PlayerEvent.Clone`).
- **Item NBT** became data components: custom stack state is `DataComponents.CUSTOM_DATA` through `util/StackData`;
  potions are `POTION_CONTENTS`; attribute modifiers are `ItemAttributeModifiers` with `ResourceLocation` ids
  (`item/ItemModifiers` holds them; ids listed below).
- **Armour materials** are registered `Holder<ArmorMaterial>`s (`item/armor/ModArmorMaterials`), same defence,
  toughness and knockback resistance; durability moved to the item properties (`ModArmorMaterials.properties`, same
  numbers as upstream's multiplier 90).
- **Enchantments are data in 1.21.** Kobeko melee uses `EnchantmentHelper.modifyDamage` and
  `doPostAttackEffects`; Kobeko armour protection sums `Enchantment.modifyDamageProtection` per stack.
- **Client.** `IClientItemExtensions` come from `item/ClientExtensionsProvider` (the 28 items that had
  `initializeClient`) and are registered in `RegisterClientExtensionsEvent`; screens in `RegisterMenuScreensEvent`;
  the quest HUD is a GUI layer `monsterexpansion:quest_hud`; models render with packed ARGB `int color`; particle
  types have `MapCodec`/`StreamCodec`s. `util/DistExecutor` is a small shim for upstream's `DistExecutor` calls.
- **Events.** Tick events are the 1.21 `Pre`/`Post` events; `LivingTickEvent` is `EntityTickEvent.Pre`;
  `LivingAttackEvent` and `LivingHurtEvent` are `LivingIncomingDamageEvent`; `LivingDamageEvent` is
  `LivingDamageEvent.Pre`.
- **Spawn placements** (`event/ModEventBusEvents`, `RegisterSpawnPlacementsEvent`, all `ON_GROUND`,
  `MOTION_BLOCKING_NO_LEAVES`, `REPLACE`): rhyza with `Mob::checkMobSpawnRules`; skrythe, leivekilth, kobeko and
  ignathos with `Animal::checkAnimalSpawnRules`.
- **Data renamed to 1.21 folders:** `recipes/` to `recipe/`, `loot_tables/` to `loot_table/`, `advancements/` to
  `advancement/`, `structures/` to `structure/`, `tags/blocks/` and `tags/items/` to `tags/block/` and `tags/item/`
  (also `minecraft/tags/item/`), `forge/biome_modifier/` to `neoforge/biome_modifier/` (type `neoforge:add_spawns`).
  Recipe results and advancement icons use `id`. The vigor belt's `forge:nbt` potion ingredients are
  `neoforge:components` on `minecraft:potion_contents`. `pack.mcmeta` is pack format 34. Worldgen (structure,
  template pool, processor list, structure set), loot tables and Better Combat `weapon_attributes` needed no change.
- **Paintings** are data-driven: upstream's `ModPaintings` registry is gone and `data/monsterexpansion/painting_variant`
  holds leivekilth (4x3), skrythe (3x3) and rhyza (4x2), asset ids `monsterexpansion:<name>`.

### Behaviour changes forced by the API

- Damage handlers that ran on `LivingHurtEvent` now run on `LivingIncomingDamageEvent`, which fires before shield
  blocking and armour; part damage, weaknesses and elemental damage are computed at the same numbers but earlier in
  the chain.
- Spear reach uses `ENTITY_INTERACTION_RANGE` (Forge's `ENTITY_REACH`); the Ignathos set bonus uses
  `BLOCK_INTERACTION_RANGE` and `ENTITY_INTERACTION_RANGE`.
- Rider seats use 1.21 attachment points: Skrythe's passenger point is `(0, height * 0.75 * 1.25, 0)`; Arborix uses
  `legacyRidingOffset` -0.35 for players. Close to upstream's offsets, not checked in game.
- Large monsters override `getDefaultDimensions` (scaled by entity scale), `canDrownInFluidType` (never drown) and
  `isFood` (now abstract; wheat, as no monster is bred).
- Leivekilth's frost walking copies vanilla's frost-walker freeze, since the enchantment's static helper is gone.
- Frostvein uses `addOrReplacePermanentModifier`; `isIndirect` checks became `!isDirect`.
- The Arborix dimension call uses `DimensionTransition`.
- The Foundry block opens with `useWithoutItem` and `openMenu(provider, pos)`. Its recipe matches against
  `recipe/FoundryInput`, the whole untrimmed 5x5 grid as upstream indexed it (1.21's `CraftingInput` trims).
  The Foundry fires a new criterion trigger `monsterexpansion:foundry_crafted` (`recipe_id`, optional `player`)
  in place of upstream's Forge hook.
- Container screens draw 1.21's blurred backdrop; the guidebook's `renderBackground` is empty, as before.
  `screen/util/InventoryEntityRender` recreates 1.20's entity preview, removed from `InventoryScreen`.
- Particle render types lost their `end()` reset (1.21 tessellation).
- `StunnedEffectEvents` uses `LivingDamageEvent.Pre`; the spire shell bulwark damages itself with
  `hurtAndBreak(amount, entity, slot)`.
- The Kobeko weapon slot accepts any stack with an attack-damage modifier (read from `ItemAttributeModifiers`);
  Foundry food checks use the `FOOD` component.
- `SetAbilityCommand.execute` was rewritten by hand (the decompiler lost it). The feedback message "Set <name>'s
  ability to <ABILITY>" is a guess at upstream's.
- `PetOwnershipSavedData` uses `SavedData.Factory`, file `monsterexpansion_pet_ownership`.
- Protection cap (mixin below): applied to the level of the data-driven `minecraft:protection` enchantment.

### Mixins (`mixins.monsterexpansion.json`, required, `defaultRequire` 1)

Common:
- `DamageSourceMixin`: adds `ICombatData` (weapon type, element, elemental damage) to `DamageSource`. No injections.
- `DefenseDamageReductionMixin`: `@Redirect` of `LivingEntity.setHealth(F)V` inside `LivingEntity.actuallyHurt`.
- `PlayerDefenseDamageReductionMixin`: `@Redirect` of `Player.setHealth(F)V` inside `Player.actuallyHurt`.
- `LivingEntityMagicAbsorbMixin`: `@Inject` at HEAD and RETURN of `LivingEntity.getDamageAfterMagicAbsorb` to set
  and clear the defender for the protection cap.
- `ProtectionEnchantmentMixin`: rewritten. `ProtectionEnchantment` is gone in 1.21; it now targets
  `Enchantment.modifyDamageProtection(ServerLevel, int, ItemStack, Entity, DamageSource, MutableFloat)` (full
  descriptor) and, for `minecraft:protection` above level 1 when a large monster attacks or the defender wears
  defense armour, re-runs it at level 1 and cancels. Same result as upstream's cap with vanilla data.
- `RangedAttributeAccessor`: `@Accessor` for `RangedAttribute.maxValue`.

Client:
- `ItemInHandLayerMixin`: `@Inject` after `ArmedModel.translateToHand` in `ItemInHandLayer.renderArmWithItem`;
  partial tick from `Minecraft.getTimer().getGameTimeDeltaPartialTick(true)`.
- `ArborixCameraMixin`: `Camera.getMaxZoom` is `(F)F` in 1.21 (was `(D)D`); the `@ModifyArg` in `setup` and the
  HEAD `@Inject` now use the float descriptor. Note NeoForge passes `getDetachedCameraDistance(...) * scale` there;
  the Arborix override still returns a flat 8.
- `PlayerBodyAnimationMixin`: `@Inject` after `EntityModel.setupAnim` in `LivingEntityRenderer.render(LivingEntity,
  FFPoseStack, MultiBufferSource, I)V`.

All targets were checked against the NeoForge 21.1.267 sources; none has been run in game yet.

## What was dropped

- **CraftTweaker and KubeJS integration** (`integration/`, `kubejs.plugins.txt`): Foundry recipes are datapack JSON
  only.
- **Epic Fight compat** (`compat/EpicFightCompat`, `MixinPreventStun`) and the Epic Fight branch in
  `AbstractLargeMonster`'s attack (shield-ignore now just calls `stopUsingItem()`). `damage_type/guard_break.json`
  keeps upstream's Epic Fight-only fields, ignored by 1.21.
- **JEI** (`recipe/jei/FoundryJeiPlugin`).
- **`block/ModPaintings`** (paintings are data, above).

Better Combat `weapon_attributes` data is kept; the dependency is optional.

## Fixes to upstream bugs

- Damage numbers drew once per GUI overlay per frame; they now draw once per frame on `RenderGuiEvent.Post`.
- The spire shell bulwark's knockback modifier got a random UUID on every call, so modifiers piled up; it now has a
  fixed id (`monsterexpansion:spire_shell_bulwark.knockback_resistance`).
- The painting variant JSONs were tag-shaped files; they are now 1.21 painting variants.

## Attribute modifier ids

`monsterexpansion:` + `kobeko.weapon_speed`, `kobeko.helmet_defense`, `kobeko.chestplate_defense`,
`effect.stunned.movement_speed`, `effect.lethargy.*`, `effect.frostvein.*`, `armor.{feet,legs,chest,head}.defense`,
`base_attack_range`, `spire_shell_bulwark.knockback_resistance`, `ignathos_set_bonus.block_reach`,
`ignathos_set_bonus.entity_reach`, `rakoth_set_bonus.step_assist`, `skrythe_set_bonus.knockback_resistance`.

## Code map (`src/main/java/net/saksolm/monsterexpansion/`)

| Package | What |
| --- | --- |
| `MonsterExpansion` | Mod entry: registers everything, config, client setup and menu screens. |
| `entity/` | `ModEntities`; `custom/` the monsters (`AbstractLargeMonster`, Skrythe, Rhyza, Leivekilth, Rakoth, Ignathos, Kobeko, Arborix), tails and parts; `ai/` goals, behaviour tree, pathfinding (`BigMobNodeProcessor`); `client/` models and renderers; `animations/` generated, untouched. |
| `item/` | `ModItems`, weapons, armour (`armor/ModArmorMaterials`), `ItemModifiers`, `ClientExtensionsProvider`. |
| `block/` | `ModBlocks`: Foundry, its placeholder, entity marker, menu and recipe types. |
| `recipe/` | `FoundryRecipe`, `FoundryInput`, `FoundryTriggers`. |
| `screen/` | Foundry menu and screen, guidebook screens, `util/InventoryEntityRender`. |
| `capabilities/` | `ModCapabilities` (attachments + capabilities) and the stun, roll, animator, weapon-state and quest implementations. |
| `network/` | `ModNetwork`, `ModPacket`, `PacketContext`, the packets. |
| `event/` | Forge-bus and mod-bus handlers (damage, capabilities, spawn placements, client events). |
| `effect/` | `ModEffects` and the effects. |
| `client/` | HUD, damage numbers, flash, distortion, render types. |
| `quest/`, `command/`, `commands/` | Quest system and its commands; `SetAbilityCommand`. |
| `data/` | Datapack managers (weapon, armour, monster reference, quests) and saved data. |
| `worldgen/` | `monsterexpansion:entity_spawner` structure processor. |
| `particles/`, `sounds/`, `config/`, `util/` | Particles, sounds, config, `StackData`, `DistExecutor`, `DefenseArmorContext`. |
| `mixin/` | Mixins above. |

## Spawning

- **Large monsters** (skrythe, rhyza, leivekilth, rakoth, ignathos) spawn at structures: `worldgen/structure/<name>_structure`
  (jigsaw, `surface_structures`, biomes `#monsterexpansion:<name>_biomes`), placed by `structure_set/<name>_placement`
  (random spread, spacing 60, separation 20). Each piece is a `structure/<name>_anchor.nbt` whose `entity_marker` block is turned
  into the monster by the `monsterexpansion:entity_spawner` processor. `#monsterexpansion:skrythe_spawn_biomes`
  (`#minecraft:is_overworld`) is only written by datagen; nothing reads it at runtime.
- **Kobeko and Arborix** spawn naturally through `neoforge/biome_modifier/add_{kobeko,arborix}_spawn.json`
  (weight 1, 1 to 1, 41 overworld biomes).
- Spawn placements as listed above.

## Added for the pack: the roll as the one dodge (#1474)

`api/PlayerRollEvent` (on `NeoForge.EVENT_BUS`, server only). `Start` is posted before a roll moves, and is
cancellable. Its speed, invulnerable ticks (upstream: 3) and food exhaustion (upstream: 0.5) can be changed.
`Evaded` is posted when the roll's invulnerability cancels a hit. Upstream decided invulnerability from the roll
timer; it is now a per-player window (`RollEventsServer.startIframes`) of the length `Start` settles on. Exile Compat's
`monsterexpansion/OneDodge` uses it: a full Adrenaline meter makes a burst roll, Dodging's bonuses widen and cheapen
every roll, and an evaded hit trains Dodging. ParCool's dodge is off (exile-rules `AgilityRules.PARCOOL_OFF`), and
Adrenaline's own dash and key are gone.

## Changed for the pack: the quest board is off (#1472)

`ServerboundStartQuestPacket.QUEST_BOARD` is false, so a client's request to start an upstream quest is dropped (the
guidebook that sends it is hidden). Quest data still loads and the test commands still start hunts. The pack's hunts
are great hunts on the reeve's notice board (Exile Legends `reeve/GreatHunts`), one per large monster, from
`data/monsterexpansion/exile/hunts/<name>.json` in this mod: species, act, biome tag, rings, dimension.

## Added for the pack: part hitboxes for any mob

Ian (2026-12-03) wants Exile Frontier's bosses to "use the monster parts system", so its part hitboxes no longer need
an `AbstractLargeMonster`. `entity/custom/MonsterPartEntity<T extends Mob & MonsterPartHost>` holds what upstream's
`LargeMonsterPartEntity` did (the weightless, unsaved hitbox the parent moves to a bone each tick, its push, its
synced size), and a hit on it calls `MonsterPartHost.hurtPart` on the parent. `LargeMonsterPartEntity` now only adds
the narrower parent type, so upstream's callers still read `part.parent` as an `AbstractLargeMonster`, which answers
`hurtPart` with its own `onPartAttacked` (hitzones, part breaks, damage numbers) as before. Two changes in behaviour:
the parent is synced by entity id instead of a UUID (upstream looked the UUID up among players only, so a client
never found it), and `resize(width, height)` sizes a hitbox outright. Exile Frontier's `boss/parts` package is the
other consumer: its `BossPartEntity` and `BedrockRig`, which feeds the server `AnimationPlayer` from a GeckoLib model.

## Added for the pack: a blow can strike the parts harder than the body (#3459)

`MonsterPreDamageEvent` gained `getPartScale`/`setPartScale` (1 by default). `AbstractLargeMonster.onPartAttacked`
multiplies what each struck logical part takes toward breaking by it, after the hitzones, and leaves the damage to the
monster's health as it was. Exile Frontier's `boss/parts/DisjointOnMonsters` sets it to 1.5 for a blow from a Disjoint
tool (Drawsteel, the Hundredcar's material), so a rakoth's tail or a leivekilth's arm breaks sooner and the monster
dies no faster.

## Added for the pack: elements and resistances from other mods (#1471)

Upstream reads a weapon's element and an armour piece's resistances only from `weapon_data` and `armor_data` by item
id. `api/ElementSources` lets other mods add what they read off a stack or a wearer: `addWeaponElement` (a stack's
element; a `weapon_data` entry with its own element wins, otherwise the strongest source, and the entry's weapon type
stays, SLASHING when there is none), `addArmorResistance` (a piece's resistances, added to its entry and shown on its
tooltip) and `addWornResistance` (what a wearer resists as a whole, in percent, added in
`MonsterElementalAttackEvents`). `ModCapabilities.weaponData`/`armorData` consult them. Both hit paths that read the
held weapon (`AbstractLargeMonster`'s part and body hits, `MonsterElementalAttackEvents.onLivingAttack`) now go through
`ElementSources.resolve`, which adds one rule: a projectile hit (`#minecraft:is_projectile`) is PIERCING, and takes
the held weapon's element only when that weapon is itself PIERCING (the bow or spear), so a sword swapped in while the
arrow flies lends nothing. Upstream read whatever was in hand as the arrow landed. Consumers: Exile Tinkers'
`compat/MonsterElements` (Fiery is FIRE and Freezing ICE, 4 a level; Fire Protection resists FIRE 12% a level a
piece, a fur-lined piece ICE 10%) and Exile Compat's `monsterexpansion/PackResistances` (Exile Core's fire and cold
pips, at the share Core lets land).
