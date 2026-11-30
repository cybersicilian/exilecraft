# Clay Soldiers, NeoForge 1.21.1 port

**Upstream:** Clay Soldiers Reborn by matthewperiut, after Slainlite's Clay Soldiers
(https://github.com/matthewperiut/clay-soldiers, `master` at `e8dd9d5`, 2024-06-27, "1/2 1.21"). Architectury
(common, fabric, neoforge) on Yarn mappings for Minecraft 1.21, NeoForge 21.0.40-beta, Architectury API 13,
GeckoLib 4.5.6.

**License:** MIT (`LICENSE`, upstream's, kept as is). Package `com.matthewperiut.clay` stays. Credit stays in
`neoforge.mods.toml`.

**What this is:** a NeoForge-only port for Friendsgiving 2027, plus a small owner layer (below). Mod id `clay` and
every registry id stay upstream's, so data, recipes and saved entities keep their names.

## How it was ported

- **Build.** One ModDevGradle project in the house pattern of `mods/terramity`: ModDevGradle 2.0.148, Java 21,
  NeoForge 21.1.267, Parchment 2024.11.17 (Mojang names), GeckoLib 4.9.5 (`geckolib-neoforge-1.21.1`, the pack's
  pin, from Modrinth's maven). `build` copies the jar to `dist/clay.jar`; the root `./gradlew buildMods` builds it and
  `pack/tools/export.sh` collects it like every other `mods/*/dist/*.jar`. Build it alone with
  `cd mods/clay-soldiers && ../../gradlew build` (the repository's wrapper, Gradle 9.2.1).
- **Architectury and Fabric are gone.** Registries are `DeferredRegister`s; attributes come from
  `EntityAttributeCreationEvent`; renderers and item tints from `EntityRenderersEvent.RegisterRenderers` and
  `RegisterColorHandlersEvent.Item`; creative tabs are plain `CreativeModeTab`s; dispenser behaviours register in
  common setup. Upgrade sync is a `CustomPacketPayload` (`clay:sync_upgrades`) registered in
  `RegisterPayloadHandlersEvent`, and a soldier's synced upgrades ride its spawn packet through
  `IEntityWithComplexSpawn` (Architectury's `EntitySpawnExtension`).
- **Yarn names became Mojang/Parchment names** throughout; the Java is rewritten against them (about 2,300 lines,
  every file under 600).
- **Tables instead of classes and registries.** The sixteen soldier variant classes, the team registry and
  `ClientInfoStorage` became `SoldierColour` (colour = team = texture = item tint; team id is upstream's, the
  ordinal). The thirteen horses are `HorseKind`. The upgrade registry is `Upgrades`, a fixed table keyed by upstream's
  upgrade ids (`clay:upgrades/soldier/stick_upgrade` and so on), since nothing else registers upgrades.
- **Mixins dropped.** `MobEntityMixin` only recorded the spawn reason so hand-placed dolls would not despawn (and lost
  it on reload, upstream's own TODO); the doll item now calls `setPersistenceRequired()`, which is saved.
  `LootTablesAccess` was unused.
- **Unused upstream code dropped:** `FindDollMountGoal`, `PickUpUpgradesGoal`, `ClayTag`, the soldier's unused
  click-to-animate toggle, `SyncUpgradesS2CPacket` (folded into the spawn data).
- **Data renamed to 1.21 folders:** `recipes/` to `recipe/`, `loot_tables/` to `loot_table/`, `tags/items/` to
  `tags/item/`. 1.21.1 fixes: the 29 loot tables' `minecraft:looting_enchant` (removed in 1.21) became
  `minecraft:enchanted_count_increase` with `minecraft:looting`, same numbers; the grassy horse recipe's
  `minecraft:grass` (renamed in 1.20.3) became `minecraft:short_grass`. Recipe results already used 1.21's `id`.
  Upstream's helper script `recipes/soldier/create_color.py` is left out of the jar.
- **Assets** are copied whole, including the textures upstream never wires up (`soldier/rare`, `soldier/unique`,
  the glass and wood soldiers, extra horse skins).

## Fixes to upstream bugs

- A dispensed soldier had no team, so the first soldier to look at it (and saving it) threw a null pointer. Colour
  now comes from the entity type, so every soldier has one.
- Leather never wore out: its hook ran only from a player's punch, and then wore the attacker's leather (a null
  pointer when the attacker had none). It now loses a point each time a soldier hits the wearer, 20 in all, as the
  README describes.
- Any wool now pads leather; upstream's `canUpgrade` accepted any wool but the item lookup only matched white wool.
- An upgrade item is used up only when the soldier actually takes it.
- The renderer's "has stick" flag never cleared after the stick broke; it now follows the main hand.
- The chestplate layer drew with colour `1` (fully transparent black); it now draws white.
- The disruptor cast the client level to a server level when used; it now acts on the server only.
- Placing a doll played its sound to everyone but the placer; now everyone hears it.

## Added: the owner layer

1. **Owner.** A soldier placed from a doll by a player (the item used on a block, not a dispenser) records that
   player. `SoldierDollEntity` implements vanilla `OwnableEntity`; the owner's UUID is saved as `Owner` in the
   entity's NBT. Dispensed and unowned soldiers behave as upstream's.
2. **Allies.** An owned soldier never targets or hurts its owner, the owner's other soldiers, or anything else
   ownable with the same owner (tamed wolves, cats, horses, modded pets): `isAlliedTo`, `canAttack` and
   `doHurtTarget` all check `isOwnerAlly`. The colour war stays: soldiers of different colours fight, except two
   soldiers with the same owner.
3. **Defence** (`DefendOwnerGoal`, top target priority, checked twice a second). In order: whatever last hurt the
   owner, whatever the owner last hit (each taken once, by timestamp, as a tamed wolf does; like a wolf this
   includes another player in PvP), then the nearest `Enemy` that targets the owner or stands within 8 blocks of
   them. Every target must be within the soldier's follow range (16 blocks) and not an ally.
4. **Following** (`FollowOwnerGoal`). With no target, an owned soldier walks toward its owner once they are more than
   8 blocks away and stops within 3. It never teleports. When the owner is offline or in another dimension the
   soldier holds position: it does not follow and does not wander.
5. **Helpers for the rest of the pack** (`com.matthewperiut.clay.ClaySoldiers`):
   - `TagKey<EntityType<?>> SOLDIERS`, the entity-type tag `#clay:soldiers` (`data/clay/tags/entity_type/soldiers.json`,
     the sixteen `clay:soldier/<colour>` types; horses are not in it). The item tag of the same name is upstream's
     and still lists the sixteen dolls.
   - `List<SoldierDollEntity> ownedBy(ServerLevel level, UUID owner)` and `int countOwnedBy(ServerLevel, UUID)`: the
     living soldiers that player placed, among the entities loaded in that level.
   - On the entity: `getOwnerUUID()`, `getOwner()` (vanilla `OwnableEntity`), `setOwnerUUID(UUID)`, `isOwned()`,
     `isOwnerAlly(Entity)`, `colour()`.

## Changed for the pack (design calls: docs/progression/design-calls-mod-wave-1130.md)

- A doll still places its whole stack, but it creates each entity with its owner and persistence set *before* it joins
  the level, and stops at the first one another mod refuses (`EntityJoinLevelEvent` cancelled): the rest stays in
  hand. Exile Core's warband cap (`combat/Warband`) uses this.
- A punch kills a soldier outright (dropping its doll, which is how dolls are picked back up) only from its owner, or
  from anyone when it has no owner. Anyone else's punch is an ordinary hit.
- A disruptor sweeps the user's own soldiers and unowned ones (a dispenser: unowned only), and every horse; never
  another player's soldiers. It no longer breaks clay blocks when nothing is in range.

## Upstream behaviour kept on purpose (worth a design look)

- A doll consumes its stack even in creative.
- Clay and terracotta disruptors have 32 and 128 uses; obsidian is unlimited (the pack cuts the last two).
- A soldier that dies in fire or lava drops a brick soldier as well as its doll (the loot table still runs); the
  same for horses. A ghast tear revives a brick doll.
- A soldier's death kills the horse it rides.
- Dispensed dolls are not persistent and count toward the creature mob cap, so they can despawn far from players.
- The gold ingot upgrade does nothing yet (upstream left it unwritten).

## Code map

`ClayMod` (entry), `ClaySoldiers` (public helpers), `registry/ClayEntities`, `registry/ClayItems`,
`entity/soldier/` (`SoldierDollEntity`, `SoldierColour`), `entity/horse/` (`HorseDollEntity`, `HorseKind`),
`entity/ai/goal/` (upstream's melee, find and follow goals; the owner layer's `DefendOwnerGoal`, `FollowOwnerGoal`),
`item/` (doll, disruptor and their dispenser behaviours), `upgrade/` (the six upgrades and `Upgrades`),
`network/SyncUpgradesPayload`, `client/` (renderers, armour layer, tints).
