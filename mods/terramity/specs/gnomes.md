# Terramity 0.9.8 gnomes and Gob: behaviour spec for a NeoForge 1.21.1 + GeckoLib 4 re-implementation

Source: decompiled Terramity 0.9.8 (Forge 1.20.1, MCreator). SRG names were resolved against the 1.20.1 official mappings (the mcterraria Forge cache). Where a name is inferred rather than looked up, the text says so. Times are in ticks (20 per second). "Box ±r" means `new AABB(c, c).inflate(r)`, a cube from c−r to c+r on every axis, not a sphere.

## 0. Identity corrections

- There is **no `terramity:gnome` entity**. `GnomeEntity` is registered as **`terramity:cave_gnome`** (`TerramityModEntities.CAVE_GNOME`). Its display name is "Gnome" and its spawn egg is "Gnome Spawn Egg".
- `RoyalGnomeEntity` is `terramity:royal_gnome` ("Royal Gnome"). It uses the `forest_gnome` texture. No separate forest gnome entity exists. `ForestGnomeRightClickedOnEntityProcedure` (diamond → blue hat) is **dead code**: nothing calls it. The blue hat comes only from a crafting recipe.
- `GobEntity` is `terramity:gob` ("Gob, King of Gnomes").

All three classes extend `Monster implements GeoEntity`, have `MobType.UNDEFINED` and call `setNoAi(false)`, and have step height 0.6. Because they are `Monster`s they are removed in Peaceful, whatever their MobCategory.

---

## 1. Cave gnome: `terramity:cave_gnome` (`GnomeEntity`)

### Registration and size
- `EntityType.Builder.of(GnomeEntity::new, MobCategory.AMBIENT)`, `sized(0.6F, 1.0F)`, tracking range 64, update interval 3, velocity updates on.
- `getDimensions` scales by 1.0, so the hitbox is 0.6 × 1.0. Eye height is the vanilla default (0.85 × height).
- Renderer shadow radius 0.3, render scale 1.0.
- Spawn egg `terramity:cave_gnome_spawn_egg`, colours primary `#0099FF` and secondary `#FF3333`.

### Attributes (`createAttributes`)
| attribute | value |
|---|---|
| movement_speed | 0.35 |
| max_health | 10.0 |
| armor | 0.0 |
| attack_damage | 3.0 |
| follow_range | 16.0 |
| knockback_resistance | 0 (default) |

XP reward (`xpReward`) is **3**.

### Spawning
- Biome modifier `data/terramity/forge/biome_modifier/cave_gnome_biome_modifier.json`: `forge:add_spawns`, biomes `forge:any`, spawner `{type: terramity:cave_gnome, weight: 15, minCount: 1, maxCount: 3}`. The spawn goes into the entity's category, AMBIENT (cap 15, despawn distance 128).
- Spawn placement (`GnomeEntity.init`): `SpawnPlacements.Type.NO_RESTRICTIONS`, heightmap `MOTION_BLOCKING_NO_LEAVES`. The predicate is `GnomeNaturalEntitySpawningConditionProcedure`: the biome at the position is in `#minecraft:is_overworld` **and not** in `#forge:is_water`. There is **no light check and no ground check**. Combined with NO_RESTRICTIONS and the AMBIENT category, gnomes can spawn anywhere in the overworld, in any light: surface, caves, mid-air.
- Structure spawns: `data/terramity/structures/chthonic_dungeon_hall_prison.nbt` stores 2 `terramity:cave_gnome` (Health 10, Texture "gnome", `PersistenceRequired: 0`), alongside villagers and a thunker. The Court of Gnomes contains **no** gnome entities.
- Persistence: none. Vanilla Monster despawn rules apply (`removeWhenFarAway` is not overridden).

### Goals (priority order)
- target 1: `HurtByTargetGoal(this).setAlertOthers()`. It is neutral and only retaliates, alerting nearby same-type mobs.
- goal 2: `MeleeAttackGoal(speed 1.0, followEvenIfNotSeen false)` with overridden `getAttackReachSqr = mobWidth*mobWidth + targetWidth`. This is an MCreator quirk: for a 0.6-wide player it gives 0.36 + 0.6 = 0.96 squared, about 0.98 blocks of reach.
- goal 3: `TemptGoal(speed 1.0, Ingredient.of(Items.DIAMOND), canScare false)`. It follows players holding a diamond.
- goal 4: `RandomLookAroundGoal`
- goal 5: `FloatGoal`
- goal 6: `RandomStrollGoal(speed 0.7)`
- goal 7: `LookAtPlayerGoal(Player, 10.0F)`

### Sounds (all vanilla ids)
- ambient: `entity.illusioner.ambient`
- step: `entity.wolf.step`, volume 0.15, pitch 1.0
- hurt: `entity.pillager.hurt`
- death: `entity.pillager.death`

### Synced data and NBT
- `SHOOT` (bool, unused). `ANIMATION` (string, default "undefined"; animation-sync channel, see §6). `TEXTURE` (string, default `"gnome"`, saved as NBT `"Texture"`).
- Hat state is **not** a synced field. It lives in `getPersistentData().getBoolean("hat")`, the ForgeData compound. In NeoForge 1.21.1, use an attachment or a synced data field instead.

### Tick (`GnomeOnEntityTickUpdateProcedure`, every tick on both sides)
- If persistent `hat == true`, call `setTexture("gnome_bald")`. The texture changes to `textures/entities/gnome_bald.png`. The model stays the same: the bald texture leaves the hat bone's UVs transparent.

### Right-click: bartering (`mobInteract` → `GnomeRightClickedOnEntityProcedure`)
`mobInteract` calls `super.mobInteract` and the procedure, then returns `sidedSuccess`. The procedure runs on **both** client and server. Only the sound is guarded, so the port should run it server-side only. Logic:

1. If persistent `hat` is already true, **do nothing at all**. A bald gnome takes no further trades, boss-drop trades included.
2. Else, if the player holds a **diamond in the main hand or the off hand** (this check comes first):
   - Remove 1 `minecraft:diamond` from the player's inventory (`Inventory.clearOrCountMatchingItems`, first matching slot in inventory order).
   - Give 1 `terramity:red_gnome_hat_helmet` (`ItemHandlerHelper.giveItemToPlayer`).
   - Set persistent `hat = true`; the gnome goes bald next tick.
   - Sound `entity.wandering_trader.yes`, SoundSource NEUTRAL, volume 1.0, pitch 1.2, at the gnome's position.
   - Particles `HAPPY_VILLAGER` ×8 at (x, y+0.2, z), spread 0.2/0.2/0.2, speed 1.0.
3. Else, if the **main-hand** item is in item tag `#terramity:boss_drop`:
   - Remove 1 item of that type from the inventory (first match in inventory order).
   - **Overwrite the main-hand slot** with `GetRandomGnomeItemProcedure()` (count 1). Anything still in the hand is lost; boss drops are unstackable, so in practice this replaces the drop.
   - Same sound and particles as above.
   - Does **not** set `hat`, so it can be repeated without limit.
4. Else, if the **off-hand** item is in `#terramity:boss_drop`: the same as step 3, but it writes to the OFF_HAND slot.

**Gnome reward table (`GetRandomGnomeItemProcedure`)**: `Mth.nextInt(rand, 0, 15)`, inclusive, so 16 equally likely outcomes (1/16 each), count 1:

| roll | item |
|---|---|
| 0 | `terramity:accursed_soul` |
| 1 | `terramity:lost_soul` |
| 2 | `terramity:spiteful_soul` |
| 3 | `terramity:iridescent_shard` |
| 4 | `minecraft:diamond` |
| 5 | `terramity:ruby` |
| 6 | `terramity:sapphire` |
| 7 | `terramity:topaz` |
| 8 | `terramity:onyx` |
| 9 | `terramity:fairy_dust` |
| 10 | `minecraft:lapis_lazuli` |
| 11 | `minecraft:honeycomb` |
| 12 | `minecraft:echo_shard` |
| 13 | `terramity:gnome_ring` |
| 14 | `terramity:toaster_tart` |
| 15 | `minecraft:emerald` |

**`#terramity:boss_drop` tag** (`data/terramity/tags/items/boss_drop.json`): gobs_claymore, gobs_gilded_hat_helmet, belt_of_the_gnome_king, super_sniffers_pelt, guided_energy_blast, giant_dungeon_slab, guardians_hand, energized_core, guardian_grimoire, giant_sniffers_hoof, evil_king_armor_helmet/chestplate/leggings/boots, archangel_halo, chthonic_shell_casing, malediction_bracelets, gundalfs_hat_helmet, gold_medal. All are `terramity:`.

Guidebook text (Patchouli `misc/gnome_bartering`): "Give any gnome a diamond, and it'll give you their hat. If you give a gnome any Terramity boss drop, it'll give you a random valuable in return."

### Death
- Custom `tickDeath`: increment `deathTime`; at **20**, call `remove(KILLED)` and `dropExperience()`, then run `GnomeDeathTimeIsReachedProcedure(x, y, z)`.
- `GnomeDeathTimeIsReachedProcedure`: if `level.canSeeSkyFromBelowWater(pos)` **and** `level.isDay()`, the gnome "turns to stone":
  - Particles `CLOUD` ×20, spread 1/1/1, speed 0.05.
  - Spawn an `ItemEntity` of `terramity:gnome_statue` (the block item) at x, y, z with pickup delay 10.
  - Sound `block.lava.extinguish`, NEUTRAL, 1.0, 1.0.
- Loot table: **none** (`loot_tables/entities/cave_gnome.json` does not exist). The only drops are XP and the daylight statue.

---

## 2. Royal gnome: `terramity:royal_gnome` (`RoyalGnomeEntity`)

The same class shape as the cave gnome. Only the differences are listed.

- Builder: `MobCategory.AMBIENT`, `sized(0.6F, 1.0F)`, tracking 64, interval 3. Hitbox 0.6 × 1.0. Shadow 0.3, scale 1.0.
- Spawn egg `terramity:royal_gnome_spawn_egg`, `#006600` / `#0099FF`.
- Default TEXTURE `"forest_gnome"` (`textures/entities/forest_gnome.png`). Nothing makes it bald; `forest_gnome_bald.png` ships unused.
- Same model and animations as the cave gnome (`geo/gnome.geo.json`, `animations/gnome.animation.json`).

| attribute | value |
|---|---|
| movement_speed | 0.375 |
| max_health | 14.0 |
| armor | 0.0 |
| attack_damage | 10.0 |
| follow_range | 32.0 |
| knockback_resistance | 0.1 |

XP reward **2**.

Goals:
- target 1: `NearestAttackableTargetGoal(Player.class, mustSee false, mustReach false)`. It is **hostile** to players.
- goal 2: `MeleeAttackGoal(speed 1.33, followEvenIfNotSeen false)`, with the same `mobWidth² + targetWidth` reach quirk.
- goal 3: `RandomLookAroundGoal`
- goal 4: `FloatGoal`
- goal 5: `RandomStrollGoal(0.7)`

(No tempt, no look-at-player, no hurt-by.)

Sounds are identical to the cave gnome (illusioner ambient, wolf step at 0.15, pillager hurt/death).

- `finalizeSpawn` → `RoyalGnomeOnInitialEntitySpawnProcedure`: particles `SPIT` ×20 at the spawn position, spread 0, speed 0.2. (SPIT was looked up in the mappings; it gives a white puff.)
- Spawning: **no natural spawns** (`init()` is empty, there is no biome modifier). They come only from Gob's summon attack (§3) and the spawn egg.
- Despawn: normal Monster rules. Royal gnomes summoned by Gob are not persistent.
- No right-click interaction, no tick procedure, no daylight statue, no loot table. Standard `tickDeath` at 20 drops XP only.

---

## 3. Gob, King of Gnomes: `terramity:gob` (`GobEntity`)

### Registration, size, flags
- Builder `MobCategory.MONSTER`, `sized(0.8F, 1.8F)`, tracking 64, interval 3.
- `getDimensions(pose)` is `super.scale(2.2F)`, so the **real hitbox is 1.76 wide × 3.96 tall**. The renderer also scales the model by 2.2. Shadow radius 0.5.
- `getStandingEyeHeight` returns a fixed **2.4**.
- Constructor sets `xpReward = 80`, `setPersistenceRequired()`, `noCulling = true`, and `moveControl = new SlowRotMoveControl(this)`.
- `removeWhenFarAway` returns false. `canChangeDimensions` returns false.
- `hurt`: **immune to `DamageTypes.FALL`** (the source returns false).
- Spawn egg `terramity:gob_spawn_egg`, `#CCCC00` / `#336600`.

### Boss bar
- `ServerBossEvent(getDisplayName(), BossBarColor.YELLOW, BossBarOverlay.NOTCHED_12)`.
- Players are added in `startSeenByPlayer` and removed in `stopSeenByPlayer`. Progress is set to `health / maxHealth` every `customServerAiStep`.

### Attributes
| attribute | value |
|---|---|
| movement_speed | 0.28 |
| max_health | 450.0 (overridden at spawn, see below) |
| armor | 4.0 |
| attack_damage | 19.0 |
| follow_range | 48.0 |
| knockback_resistance | 4.0 (any value ≥ 1 means immune) |
| attack_knockback | 2.0 |

### Health scaling at spawn (`finalizeSpawn` → `GobScalingProcedure`)
1. Set the max_health base to config `TerramityBossHealthConfigConfiguration.GOBHEALTH` ("Gob, King of Gnomes Health", default **450.0**), then heal to full.
2. `MultiplayerBossScalingProcedure`, only if config `MULTIPLAYERBOSSHEALTHSCALING` (default true):
   - Count non-spectator Players in a box ±32 around the spawn position.
   - `healthScaling = 1.0 + 0.667 × playerCount`, applied **only if playerCount > 1**: max_health base ×= healthScaling, then heal to full.
   - Note the off-by-one: 2 players give ×2.334 (1050.3 HP), 3 players ×3.001.

### Movement control (`net.mcreator.terramity.SlowRotMoveControl`)
A copy of vanilla `MoveControl` with turning slowed down:
- In MOVE_TO the yaw turns toward the target by at most `5.0 + additionalRot × 5.0` degrees per tick. `additionalRot` grows by 0.1 per moving tick, up to 1.0, so the limit runs from 5 to 10 degrees per tick. It decays by 0.03 per tick when the mob is idle or has arrived.
- Speed is `speedModifier × movement_speed`.
- Jump conditions are vanilla: the target is higher than the step height and horizontally within `max(1, width)`, or the mob is inside a non-empty collision shape that is not a door (`BlockTags.DOORS`) or fence (`BlockTags.FENCES`).
- STRAFE and JUMPING are vanilla.

### Goals
- target 1: `NearestAttackableTargetGoal(Player.class, mustSee false, mustReach false)`
- goal 2: `MeleeAttackGoal(speed 1.0, followEvenIfNotSeen **true**)`:
  - `getAttackReachSqr` returns a fixed **7.84** (2.8 blocks).
  - `canUse` and `canContinueToUse` also require that Gob does **not** have the effect `terramity:entity_attacking` (`DuskrokCanAttackConditionProcedure`, shared with Duskrok).
  - The vanilla 1.20.1 melee cooldown is 20 ticks. Each hit deals 19 damage with attack_knockback 2.
- target 3: `HurtByTargetGoal(this)`
- goal 4: `FloatGoal`

There is no wander or look goal, so with no target Gob stands still in its idle animation.

### Sounds
- ambient: none
- step: `entity.iron_golem.step`, 0.15 / 1.0
- hurt: `entity.vindicator.hurt`
- death: `entity.vindicator.death`

### The `entity_attacking` lock (`terramity:entity_attacking`, `EntityAttackingMobEffect`)
- A NEUTRAL effect, colour 0xFF000000, hidden from the inventory and HUD.
- When applied: movement_speed base −30. When it expires or is removed: +30. The speed clamps to 0, so Gob is **rooted**.
- Abilities apply it with amplifier 10000, `ambient=false`, `visible=false`. Duration varies by move.
- While active: the melee goal is disabled, the ability timer does not advance, and no new ability starts.
- Port suggestion: a transient attribute modifier keyed by id, or a simple "busy until tick N" field. Keep the semantics: rooted, no melee, no ability ticking.

### Ability scheduler (`GobOnEntityTickUpdateProcedure`, every tick from `baseTick`; effectively server-only because the target is null on the client)
Synced int `DATA_timer` is saved as NBT `"Datatimer"`. `DATA_jump_timer` (`"Datajump_timer"`) and `DATA_can_jump` (`"Datacan_jump"`) are saved but **never used**. `SHOOT` is unused.

Each tick, **if** `getTarget()` is a LivingEntity **and** Gob lacks `entity_attacking` **and** `health > 10.0`:
- If `DATA_timer >= 50`:
  - Set the timer to 0.
  - Roll `Mth.nextInt(rand, 0, 5)`, inclusive, so 1/6 each.
  - `lookAt(Anchor.EYES, target feet position)`, which snaps yaw and pitch.
  - Dispatch:

    | roll | animation (`setAnimation`) | procedure |
    |---|---|---|
    | 0 | `projectile` | `GobProjectileProcedure` |
    | 1 | `spin` | `GobSpinProcedure` |
    | 2 | `jump` | `GobJumpProcedure` |
    | 3 | `point` | `GobSummonProcedure` |
    | 4 | `punch` | `GobPunchProcedure` |
    | 5 | `slam` | `GobSlamProcedure` |

- Else `DATA_timer += 1`.

Below 10 HP Gob stops using abilities and only melees. Abilities use `TerramityMod.queueServerWork(delay, runnable)`, a server-tick delayed task. In every ability, `x, y, z` are Gob's position **when the ability started**: sounds play there, and the Y of spawned fangs and gnomes comes from it. Raycasts use Gob's eye position and **current** view vector when the delayed task fires. Because Gob is rooted and the melee goal is off, the facing usually stays as set by `lookAt`.

The resulting cadence (approximate, from the timer writes below) is about 60 to 110 ticks between abilities.

#### Ability 0: Projectile (animation `projectile`, 2.4 s)
- Immediately: `DATA_timer = -50`. **No** `entity_attacking`, so Gob keeps walking and meleeing. The next ability comes about 100 ticks later.
- +17, if health > 0:
  - Sound `item.firecharge.use`, HOSTILE, volume 2.0, pitch 0.8.
  - Raycast `ClipContext(eye, eye + look×3.0, OUTLINE, NONE)` and take the hit block position (int coordinates).
  - Every LivingEntity except Gob in a box ±2.0 around that point takes **32.0 damage**, `DamageTypes.MOB_ATTACK` with Gob as the attacker.
  - Fire **5 soulshots** (`terramity:soulshot_projectile_projectile`):
    - Arrow base damage 15.0, knockback 0, owner Gob, silent.
    - Start position (x, eyeY − 0.1, z).
    - `shoot(look.x, look.y, look.z, velocity 1.0, inaccuracy 25.0)`, a wide spread.

#### Ability 1: Spin (animation `spin`, 2.68 s)
- `entity_attacking` for 45 ticks.
- At +25, +31 and +36:
  - Particles `terramity:shiny_glint` ×5 at Gob's position (y+0.8), spread 2.5/0.2/2.5, speed 0.
  - Every LivingEntity except Gob in a box ±4.5 around Gob's feet takes **25.0 MOB_ATTACK** damage, attacker Gob.
  - At +25 only, also play sound `terramity:sword_sharpen`, HOSTILE, 2.0/1.0.
- +40: `DATA_timer = 0`. Then a 50% chance (`nextInt(1,2) == 2`) to chain straight into **Jump**: `setAnimation("jump")` and `GobJumpProcedure`.

#### Ability 2: Jump (animation `jump`, 2.28 s)
- `entity_attacking` for 35 ticks.
- +16, if a target exists:
  - Sound `terramity:poof`, NEUTRAL, 2.0/1.0.
  - `setDeltaMovement((target.x − gob.x)/6, 1.0, (target.z − gob.z)/6)`, a leap toward the target.
  - Particles `SPIT` ×50 at y+0.5, spread 0.3/0/0.3, speed 0.05.
- No landing damage (Gob is fall-immune).
- +40: `DATA_timer = 30`, so the next ability comes about 20 ticks later.

#### Ability 3: Summon gnomes (animation `point`, 2.125 s)
- `entity_attacking` for 40 ticks.
- +20:
  - Sounds, all NEUTRAL 2.0/1.0: `entity.evoker.celebrate`, `entity.illusioner.ambient`, `entity.villager.trade`, `entity.illusioner.cast_spell`.
  - Then 4 times:
    - Raycast eye + look×3.8 (OUTLINE, no fluid) and take the hit block's X and Z.
    - Particles `terramity:bomb_smoke` ×8 and `terramity:bomb_smoke_dark` ×8 at (hitX, startY, hitZ), spread 0.3, speed 0.2.
    - Spawn a `terramity:royal_gnome` at `BlockPos.containing(hitX + U(−0.5,0.5), startY, hitZ + U(−0.5,0.5))`, `MobSpawnType.MOB_SUMMONED`, velocity 0.
  - That makes **4 royal gnomes per cast**, with **no cap** on how many exist.
- +40: `DATA_timer = -10`.

#### Ability 4: Punch (animation `punch`, 2.0 s)
- `entity_attacking` for 35 ticks.
- Immediately:
  - Sound `entity.illusioner.prepare_mirror`, HOSTILE, 2.0/1.0.
  - `setNoGravity(true)`. If Gob was airborne, for example after a jump, it hangs in the air.
- +20, if health > 0: `GobSlamEffectProcedure` at (raycast eye + look×2.0 → hit block X, startY, hit block Z).
- +40: `DATA_timer = -20`, `setNoGravity(false)`.

`GobSlamEffectProcedure(x, y, z)`:
- Every Player in a box ±24 around the point gets `terramity:trembling` for 40 ticks, amplifier 0, ambient=true, visible=false.
- Two empty-string commands run; these are no-ops left over from MCreator and can be dropped.
- Sound `terramity:massive_thud`, HOSTILE, volume **5.0**, pitch **0.8**.
- `GobWaveEffect.createShockwave(level, new BlockPos((int)x, (int)y − 1, (int)z), maxRadius 8, damage 20)`.

**Shockwave (`net.mcreator.terramity.GobWaveEffect`)**:

For each radius r = 2 … 8, every block position at the center's Y with `r − 0.5 ≤ sqrt(dx²+dz²) ≤ r + 0.5` is processed after a delay of **r × 4 ticks** (8, 12, …, 32). This gives an expanding ring. For each position:
- Particle `sweep_attack` at (pos + 0.5, y + 1.1, pos + 0.5), count 1 (run as a command).
- If config `MOB_GRIEFING` ("MobGriefing", default true) is on, and the block is not AIR, not WATER and not empty:
  - `/summon falling_block ~ ~0.5 ~ {BlockState:{Name:"<block id>"},Time:1,Motion:[0.0,0.2,0.0]}`, then `/fill ~ ~ ~ ~ ~ ~ air replace`.
  - The floor block pops up and falls back as a falling block.
  - Quirks to decide on in the port: it uses the block's **default state** (properties are lost), and the `/fill` deletes block entities and their contents. Nothing protects unbreakable blocks such as bedrock. A sane port should skip block entities and blocks with negative hardness, keep the state, and respect the `mobGriefing` gamerule.
- Every LivingEntity that is not a GobEntity and overlaps `new AABB(pos).inflate(0.5)` takes **20 damage of type FALL** (no attacker, so Feather Falling and fall immunity reduce or negate it). Its Y velocity is then set to **0.8**, launching it.
  - The box spans center Y −0.5 to +1.5. With the center at Gob's Y −1, it catches entities standing at Gob's ground level.
  - Invulnerability frames (10 ticks) mean that, in practice, one entity is hit once per pass.

#### Ability 5: Slam (animation `slam`, 2.25 s)
- `entity_attacking` for 35 ticks. `setNoGravity(true)` immediately.
- +25, if health > 0:
  - Schedule +4 more ticks (at +29): sound `terramity:massive_thud`, HOSTILE, 2.0/1.0, at the start position.
  - Run `GobSlamSummoningProcedure(level, startY, gob)` now.
  - Every Player in a box ±24 around the start position gets `trembling` for 40 ticks, amplifier 0, ambient, no particles.
- +40: `DATA_timer = -20`, `setNoGravity(false)`.

`GobSlamSummoningProcedure` (a fang line):
- Start with `xR = zR = 4.0`. Loop `N = Mth.nextInt(rand, 25, 30)` times (25 to 30 inclusive). Each iteration adds 0.6 to both `xR` and `zR`, then spawns two vanilla **`minecraft:evoker_fangs`** (`MOB_SUMMONED`, velocity 0, Y = startY):
  1. Near fang: X = block X of raycast eye + look × (U(−0.05·xR, 0.05·xR) + 2.0). Z = block Z of a separate raycast eye + look × (U(−0.05·zR, 0.05·zR) + 2.0). This lands about 2 blocks in front of Gob.
  2. Far fang: X = block X of raycast eye + look × xR, plus U(−0.3·xR, 0.3·xR). Z = block Z of raycast eye + look × zR, plus U(−0.3·zR, 0.3·zR).
- The far fangs form a widening cone from about 4.6 out to 22 blocks along Gob's facing. Raycasts stop at blocks.
- The fangs have **no owner** and the default warmup of 0, so they bite at once for vanilla 6 magic damage to **any** LivingEntity they touch. Vanilla ownerless fangs can also hit Gob itself; the near fang sits close to Gob's 0.88 half-width. Decide in the port whether to set Gob as owner (recommended).

### The `trembling` effect (`terramity:trembling`, `TremblingMobEffect`)
- NEUTRAL, colour 0xFF000000, hidden from HUD and inventory, no curative items.
- Ticks every tick. Let d = min(remaining duration, 40). With 50% chance yaw changes by +0.05·d, otherwise −0.05·d. Independently, with 50% chance pitch changes by +0.05·d, otherwise −0.05·d.
- Body and head yaw and the previous rotations are set to match. The result is screen shake.
- The 40-tick application gives a jitter of up to ±2° per tick, fading as the effect runs out.
- Lang: `effect.terramity.trembling` = "Trembling".

### Soulshot projectile (`terramity:soulshot_projectile_projectile`, `SoulshotProjectileProjectileEntity extends AbstractArrow`)
- MISC, 0.5 × 0.5, tracking 64, interval **1**.
- Renderer: custom model `Modelgunkshot_projectile`, texture `textures/entities/soulshot.png`.
- `getPickupItem` / `getItem` return `terramity:dimlite_round_projectile`, gun ammo that is **cut content**. Substitute any item: it is only used for pickup, and pickup never happens.
- Flight tick: particles `SOUL_FIRE_FLAME` ×2, speed 0.033. When `inGround`, `discard()`.
- Hitting an entity: vanilla arrow damage ⌈speed × 15⌉ (≈15) from the owner. `doPostHurtEffects` removes the stuck-arrow count it added.
- Hitting an entity or a block (block-hit uses the block's int coordinates): `SoulshotProjectileProjectileHitsLivingEntityProcedure`:
  - **All** entities in a box ±1.0 (Gob and items included) are set on fire for 6 s and take **5.0 `DamageTypes.EXPLOSION`** damage with no attacker.
  - Particles `SOUL_FIRE_FLAME` ×100, speed 0.1. Sound `block.soul_soil.break`, HOSTILE, 2.0/1.0.
  - `discard()`.
- The same projectile is used by Gob's Claymore (§5).

### Death
- Loot drops at the moment of death (vanilla `die`).
- Custom `tickDeath`: increment `deathTime`; at **95**, `remove(KILLED)`, `dropExperience()` (80 XP), then `GobDeathTimeIsReachedProcedure`: particles `CLOUD` ×90, spread 1/1/1, speed 0.2; sound `entity.generic.extinguish_fire`, NEUTRAL, 2.0/1.0.
- Renderer `getDeathMaxRotation` returns 0, so Gob does not tip over and the `death` animation plays instead.

### Boss despawn when a player dies (`GobThisEntityKillsAnotherOneProcedure`, `@EventBusSubscriber` on `LivingDeathEvent`, also called from Gob's `awardKillScore`)
- On any death where the dead entity is a Player, the killer (`source.getEntity()`) is not null, and config `BOSS_DESPAWN` ("Can Bosses Despawn", default true) is on:
  - For **each** GobEntity in a box ±24 around the death position, after 20 ticks, if the dead player's health is still ≤ 0:
    - Play the Gob death effects (CLOUD ×90 and the extinguish sound) at the player's death position.
    - `discard()` the **killer**.
- The literal behaviour has a bug: if a royal gnome lands the killing blow near Gob, the gnome is discarded, not Gob.
- The intent is "Gob despawns, with a poof, when it kills the player or the player dies in its arena". Port the intent: if a player dies within 24 blocks of a Gob and the config is on, despawn the Gob after 20 ticks with the poof.

### Loot table `data/terramity/loot_tables/entities/gob.json`
| pool | rolls | entries (each weight 1) |
|---|---|---|
| 1 | 1 | `terramity:gobs_gilded_hat_helmet` ×1 \| `terramity:gobs_claymore` ×1 \| `terramity:belt_of_the_gnome_king` ×1 |
| 2 | 2–3 | `minecraft:diamond` 1–3 \| `terramity:iridescent_shard` 1–3 \| `terramity:ruby` 1–3 \| `terramity:sapphire` 1–3 \| `terramity:topaz` 1–3 \| `terramity:onyx` 1–3 |
| 3 | 1 | `minecraft:gold_ingot` 4–7 |
| 4 | 1 | `terramity:lost_soul` 2–3 |
| 5 | 1 | `terramity:dimlite_upgrade_smithing_template` ×1 \| `terramity:virentium_upgrade_smithing_template` ×1 |
| 6 | 1 | `terramity:music_sheet_of_the_gnome_king` ×1 |

`random_sequence`: `terramity:entities/gob`. XP is 80.

---

## 4. Summoning: golden gnome statue and Court of Gnomes

### Blocks
- `terramity:golden_gnome_statue` (`GoldenGnomeStatueBlock`):
  - Properties: stone map colour defaults, instrument BASEDRUM, SoundType STONE, strength **20.0** hardness / **5.5** resistance, `requiresCorrectToolForDrops`, `noOcclusion`, `isRedstoneConductor = false`.
  - `propagatesSkylightDown = true`, light block 0.
  - Visual shape empty. Outline and collision shape `box(4,0,4, 12,16,12)` for every facing.
  - `FACING` horizontal; on placement it faces the opposite of the player's horizontal direction.
  - Tags: `minecraft:mineable/pickaxe`, `minecraft:needs_diamond_tool`.
  - Loot: drops itself (`survives_explosion`).
- `terramity:gnome_statue` (`GnomeStatueBlock`): identical except strength **2.5** / 5.5 and no `needs_diamond_tool` (pickaxe tag only). It has no interaction. Loot: itself. It is also the daylight drop of a cave gnome (§1).
- Models: `models/custom/golden_gnome_statue.json` and `models/custom/gnome_statue.json` (block models), textures `textures/block/golden_gnome_statue.png` and `textures/block/gnome_statue.png`.

### Use (`GoldenGnomeStatueBlock.use` → `GoldenGnomeStatueOnBlockRightClickedProcedure`; `use` always returns SUCCESS and runs on both sides)
Only when the **main-hand** item is `terramity:red_gnome_hat_helmet` (the off hand is not checked; the blue hat does **not** work):
1. Remove 1 red gnome hat from the inventory.
2. For every Player in a box ±32 around the statue, run `title @s title "§6§l§oGob"` and `title @s subtitle "§7§lKing of Gnomes"`. In a port, send a title packet with gold bold italic "Gob" and grey bold "King of Gnomes".
3. Replace the block with `gnome_statue` default state (flags 3). This blocks a second use during the countdown.
4. Particles `LARGE_SMOKE` ×50 at (x+0.5, y, z+0.5), spread 0/0.5/0, speed 0.03.
5. Sound `terramity:bottlepop`, NEUTRAL, 1.0/1.0.
6. +100 ticks:
   - Sound `terramity:hexed`, NEUTRAL, 1.0/1.0.
   - Particles `CLOUD` ×200 at (x, y+10, z), speed 0.2.
   - Spawn **Gob** at `BlockPos(x, y+10, z)`, `MOB_SUMMONED`, zero velocity. Its finalizeSpawn runs the health scaling. It then drops 10 blocks, fall-immune.
   - Set the block back to `golden_gnome_statue` **default state**, so facing resets to NORTH. The statue is reusable.

### Court of Gnomes structure
- `worldgen/structure/court_of_gnomes.json`:
  - `minecraft:jigsaw`, start_pool `terramity:court_of_gnomes`, size 1, max_distance_from_center 40.
  - biomes `#terramity:has_structure/court_of_gnomes_biomes`, step `surface_structures`, terrain_adaptation `beard_thin`.
  - start_height absolute −1, `project_start_to_heightmap: WORLD_SURFACE_WG`, no spawn_overrides.
- Biome tag: `#forge:is_swamp`, `minecraft:dark_forest`, `minecraft:swamp`.
- Structure set: random_spread, triangular, spacing 46, separation 15, salt 57801474.
- Template `structures/court_of_gnomes.nbt`:
  - Size 37 × 40 × 54. Mostly stone, stone bricks, mangrove and dark-oak wood, glowstone, candles, 4 netherrack with fire.
  - Exactly 1 `terramity:golden_gnome_statue`. **No entities.**
- The guidebook calls Gob "the first boss in Terramity's progression" and recommends diamond or netherite armour.

---

## 5. Items

| id | class | facts |
|---|---|---|
| `terramity:red_gnome_hat_helmet` | `RedGnomeHatItem.Helmet` (ArmorItem, HELMET) | Material "red_gnome_hat": durability 11×15 = **165**, defence **2**, enchantability 9, toughness 0, knockback resistance 0, repair `minecraft:string`, equip sound `item.armor.equip_leather`. Worn model `client/model/Modelgnome_hat` (layer `Modelgnome_hat.LAYER_LOCATION`), texture `terramity:textures/entities/gnome.png`. Item texture `textures/item/red_gnome_hat.png`. Sources: diamond barter with a cave gnome. Use: summon key for Gob. JEI: "Can be obtained by trading in a diamond with a gnome…" |
| `terramity:blue_gnome_hat_helmet` | `BlueGnomeHatItem.Helmet` | Same stats; material "blue_gnome_hat"; texture `textures/entities/forest_gnome.png`. Recipe `blue_gnome_hat_recipe.json`: shapeless red_gnome_hat_helmet + `minecraft:blue_dye`. Cosmetic only. |
| `terramity:gobs_gilded_hat_helmet` | `GobsGildedHatItem.Helmet` | Durability 11×33 = **363**, defence **4**, enchantability 30, toughness **2.5**, knockback resistance **0.1**, repair `minecraft:gold_ingot`, equip leather. Worn model `Modelgobs_gilded_hat`, texture `textures/entities/gob.png`. Boss drop. *Terramity armour: may be cut.* |
| `terramity:gobs_claymore` | `GobsClaymoreItem` (SwordItem) | Tier: uses 2031, speed 9, damage bonus 5.5, level 4, enchantability 30, repair `minecraft:iron_ingot`. Sword `(tier, 3, -3.3F)`, so about 9.5 attack damage and 0.7 attack speed. BetterCombat `weapon_attributes/gobs_claymore.json`: parent `bettercombat:claymore`, attack_range 2.8. In the swords tag. Right-click (`GobsClaymoreRightclickedProcedure`): 3 soulshots (base damage 6, velocity 2.0, inaccuracy 10.0), sound `item.firecharge.use` PLAYERS 2.0/1.0, cooldown **300**, 1 durability, swings the hand. *Terramity weapon: may be cut.* |
| `terramity:belt_of_the_gnome_king` | `BeltOfTheGnomeKingItem` (Curios `belt`) | Stack 1. Curio renderer `BeltOfTheGnomeKingRenderer`, texture `textures/entities/gob_belt.png`. Dash key (default V, `DashAbilityOnKeyPressedProcedure`): applies `terramity:dash_cooldown` for `100 × AgilityRingMath` ticks, then `GnomeKingDashProcedure`. The dash does nothing while elytra-flying; otherwise it sets velocity (look.x × 1.7, **0.8**, look.z × 1.7), plays sound `terramity:poof` NEUTRAL 1/1, spawns particles SPIT ×50 (spread 1/0/1, speed 0.05) and removes `terramity:slam_state`. *Accessory: may be cut.* |
| `terramity:gnome_ring` | `GnomeRingItem` (Curios `ring`) | Stack 1. While equipped: Haste III (DIG_SPEED amplifier 2, 5 ticks, refreshed each curio tick, no particles). `GnomeRingProcProcedure` (LivingHurtEvent): if the attacker wears it, damage ×0.8. Does not stack. Source: gnome boss-drop barter. *Accessory: may be cut.* |
| `terramity:music_sheet_of_the_gnome_king` | `MusicSheetOfTheGnomeKingItem` | Rarity EPIC, stack 1. Played through the ocarina (`MusicSheetBuffsProcedure` → `GnomeKingBuffProcedure`). Base Haste: 2400 ticks, effect level 1. "everlasting" ×1.5 duration; "bolstering" +1 level. songID 2 → amplifier +1 more; songID 3 → double duration. Tooltip says Haste II for 120 s. Calls `BuffEffectFireyProcedure`. *Music sheet / ocarina: cut.* |
| `terramity:gnome_statue`, `terramity:golden_gnome_statue` | BlockItems | see §4 |
| spawn eggs | `ForgeSpawnEggItem` | `cave_gnome_spawn_egg`, `royal_gnome_spawn_egg`, `gob_spawn_egg` (colours above) |

---

## 6. GeckoLib assets and animation wiring

| mob | geo | animations | texture(s) | render scale | render type |
|---|---|---|---|---|---|
| cave_gnome | `assets/terramity/geo/gnome.geo.json` (64×64; bones leftLeg, rightLeg, body, head, hat, nose, arms) | `animations/gnome.animation.json` | `textures/entities/gnome.png`, `gnome_bald.png` | 1.0 | `RenderType.entityTranslucent` |
| royal_gnome | same geo | same anims | `textures/entities/forest_gnome.png` (`forest_gnome_bald.png` unused) | 1.0 | entityTranslucent |
| gob | `geo/gob.geo.json` (74×74; bones gob, upper, neck, head, leftArm, rightArm, sword, leftLeg, rightLeg; visible bounds 3 × 4.5) | `animations/gob.animation.json` | `textures/entities/gob.png` | 2.2 | entityTranslucent |

The texture path is `"textures/entities/" + entity.getTexture() + ".png"`, driven by the synced TEXTURE string. All three models set the `head` bone's rotX from headPitch and rotY from netHeadYaw, in degrees converted to radians.

Animation names, exactly as in the json:
- `gnome.animation.json`:
  - `idle` (3.6 s, loop)
  - `walk` (0.36 s, loop)
  - `attack` (0.36 s, play once)
- `gob.animation.json`:
  - `idle` (2.6 s, loop)
  - `walk` (2.4 s, loop)
  - `attack` (0.48 s)
  - `projectile` (2.4 s)
  - `spin` (2.68 s)
  - `jump` (2.28 s)
  - `slam` (2.25 s)
  - `point` (2.125 s)
  - `punch` (2.0 s)
  - `death` (5.0 s)
  - `empty` (loop; unused)
- No sound or particle keyframes in either file.

Controllers (identical layout for all three; transition ticks **4** for the gnomes and **0** for Gob):

1. `"movement"`: only when `animationprocedure == "empty"`.
   - If not moving and |limbSwingAmount| < 0.15, loop `idle`. Otherwise loop `walk`.
   - Gob only: when idle and `isDeadOrDying()`, play `death` instead of `idle`.
   - When `animationprocedure != "empty"`, the controller STOPs.
2. `"attacking"`:
   - When `getAttackAnim(partialTick) > 0` (the swing set by `MeleeAttackGoal`'s `swing`), latch `swinging` for 7 game ticks.
   - While latched and the controller is stopped, force a reset and play `attack` once.
3. `"procedure"`: plays the one-shot animation named in `animationprocedure`, then resets it to `"empty"` when that animation finishes.
   - Server code calls `setAnimation(name)`, which writes the synced `ANIMATION` string.
   - Each client tick, `EntityAnimationFactory` copies a non-"undefined" `ANIMATION` into the client-side `animationprocedure` and writes "undefined" back.
   - In GeckoLib 4 this whole channel is simpler as server-triggered animations: `triggerAnim("procedure", name)` with `triggerableAnim` entries for projectile, spin, jump, point, punch and slam.

Which animation plays when:
- Gnomes: idle or walk; `attack` on each melee swing.
- Gob:
  - idle or walk; `attack` on each melee swing.
  - `projectile`, `spin`, `jump`, `point` (summon), `punch` and `slam` when the ability starts. A chained jump after a spin re-triggers `jump`.
  - `death` while dying (the body is removed at 95 ticks, before the 5 s animation ends).

---

## 7. Sounds used (from `assets/terramity/sounds.json`; none of these mobs has its own entity sound event)

| id | file | subtitle | used by |
|---|---|---|---|
| `terramity:sword_sharpen` | `sounds/sword_sharpen.ogg` | none | Gob spin, first hit (+25) |
| `terramity:poof` | `poof.ogg` | `subtitles.poof` "Poof" | Gob jump (+16); belt dash |
| `terramity:massive_thud` | `massive_thud.ogg` | none | Gob slam (+29, 2.0/1.0); punch shockwave (5.0/0.8) |
| `terramity:bottlepop` | `bottlepop.ogg` | `subtitles.bottlepop` "Pop" | statue activated |
| `terramity:hexed` | `hexed.ogg` | `subtitles.hexed` "Hexed" | Gob appears (+100) |

Vanilla ids used: entity.illusioner.ambient, entity.wolf.step, entity.pillager.hurt, entity.pillager.death, entity.wandering_trader.yes, block.lava.extinguish, entity.iron_golem.step, entity.vindicator.hurt, entity.vindicator.death, entity.generic.extinguish_fire, item.firecharge.use, entity.evoker.celebrate, entity.villager.trade, entity.illusioner.cast_spell, entity.illusioner.prepare_mirror, block.soul_soil.break.

---

## 8. Procedure index

| class | used by | what it does |
|---|---|---|
| `GnomeNaturalEntitySpawningConditionProcedure` | cave_gnome spawn placement | biome in `#minecraft:is_overworld` and not in `#forge:is_water` |
| `GnomeOnEntityTickUpdateProcedure` | cave_gnome tick | persistent `hat` → texture `gnome_bald` |
| `GnomeRightClickedOnEntityProcedure` | cave_gnome interact | diamond → red hat and bald; boss drop → random valuable |
| `GetRandomGnomeItemProcedure` | barter | uniform 1 of 16 items (§1) |
| `GnomeDeathTimeIsReachedProcedure` | cave_gnome tickDeath@20 | daylight and open sky → drop gnome_statue, cloud, lava-extinguish sound |
| `ForestGnomeRightClickedOnEntityProcedure` | **unused** | would trade a diamond for the blue hat |
| `RoyalGnomeOnInitialEntitySpawnProcedure` | royal_gnome finalizeSpawn | SPIT ×20 puff |
| `GobScalingProcedure` | Gob finalizeSpawn | max HP from config (450), heal, then multiplayer scaling |
| `MultiplayerBossScalingProcedure` | shared boss helper | ×(1 + 0.667·players) if more than 1 non-spectator player within ±32 |
| `GobOnEntityTickUpdateProcedure` | Gob tick | ability timer and dispatcher (§3) |
| `DuskrokCanAttackConditionProcedure` | Gob melee goal | false while `entity_attacking` is active |
| `GobProjectileProcedure` | ability 0 | 32 area damage ahead and 5 soulshots |
| `GobSpinProcedure` | ability 1 | 3 × 25 damage in ±4.5, 50% chain into jump |
| `GobJumpProcedure` | ability 2 | leap toward the target |
| `GobSummonProcedure` | ability 3 | 4 royal gnomes 3.8 blocks ahead |
| `GobPunchProcedure` | ability 4 | hover, then slam effect 2 blocks ahead |
| `GobSlamEffectProcedure` | punch | trembling to players in ±24, thud, shockwave (radius 8, 20 FALL damage, launch 0.8, block pop-up) |
| `GobSlamProcedure` | ability 5 | hover, thud, fang cone, trembling |
| `GobSlamSummoningProcedure` | slam | 2×(25–30) ownerless evoker fangs in a cone |
| `GobWaveEffect` (class, not a procedure) | slam effect | ring shockwave, 4 ticks per radius |
| `GobDeathTimeIsReachedProcedure` | Gob tickDeath@95; despawn | CLOUD ×90 and extinguish_fire sound |
| `GobThisEntityKillsAnotherOneProcedure` | LivingDeathEvent and Gob awardKillScore | boss despawn when a player dies near Gob (§3) |
| `EntityAttackingEffectStartedappliedProcedure` / `…ExpiresProcedure` | `entity_attacking` effect | movement_speed base −30 / +30 |
| `TremblingOnEffectActiveTickProcedure` | `trembling` effect | camera jitter |
| `SoulshotProjectileProjectileHitsLivingEntityProcedure` / `…WhileProjectileFlyingTickProcedure` | soulshot | ±1 AoE: 5 explosion damage and 6 s fire; flame trail |
| `GoldenGnomeStatueOnBlockRightClickedProcedure` | golden statue use | red hat → title, 100-tick countdown, Gob at +10 Y |
| `GobsClaymoreRightclickedProcedure` | claymore | 3 soulshots, cooldown 300 |
| `GnomeKingDashProcedure` | belt dash key | dash 1.7 horizontal, 0.8 up |
| `GnomeRingBaubleIsEquippedProcedure` / `GnomeRingProcProcedure` | gnome ring | Haste III / −20% damage dealt |
| `GnomeKingBuffProcedure` | music sheet | Haste, 2400 ticks base |

---

## 9. Dependencies on other Terramity content (decide before porting)

- **Custom effects**: `terramity:entity_attacking` (the Gob lock; reimplement as internal state) and `terramity:trembling` (screen shake; shared with Uvogre, Ultra Sniffer and other mobs). `terramity:slam_state` and `terramity:dash_cooldown` only matter for the belt.
- **Custom particles**: `terramity:shiny_glint` (spin), `terramity:bomb_smoke` and `terramity:bomb_smoke_dark` (summon). Vanilla particles used: CLOUD, SPIT, HAPPY_VILLAGER, LARGE_SMOKE, SOUL_FIRE_FLAME, sweep_attack.
- **Config** `TerramityBossHealthConfigConfiguration`: `GOBHEALTH` 450.0, `MULTIPLAYERBOSSHEALTHSCALING` true, `BOSS_DESPAWN` true, `MOB_GRIEFING` true.
- **Soulshot projectile** `terramity:soulshot_projectile_projectile`: keep it (Gob's ranged attack). Its item supplier `terramity:dimlite_round_projectile` is **gun ammo (cut)**; replace it.
- **Cut, or likely cut, items referenced**:
  - Weapons: `terramity:gobs_claymore` (BetterCombat attributes).
  - Armour: `terramity:gobs_gilded_hat_helmet`, plus the boss_drop tag's `evil_king_armor_*`, `gundalfs_hat_helmet`, `archangel_halo`.
  - Accessories (Curios): `terramity:belt_of_the_gnome_king`, `terramity:gnome_ring`, `malediction_bracelets`.
  - Music sheet / ocarina: `terramity:music_sheet_of_the_gnome_king`.
  - Ores, metals and gems: `terramity:ruby`, `sapphire`, `topaz`, `onyx`, `iridescent_shard`, `dimlite_upgrade_smithing_template`, `virentium_upgrade_smithing_template`.
  - Guns: `dimlite_round_projectile`, `chthonic_shell_casing`.
  - Other Terramity drops in the barter table and boss_drop tag: `accursed_soul`, `lost_soul`, `spiteful_soul`, `fairy_dust`, `toaster_tart`, `super_sniffers_pelt`, `guided_energy_blast`, `giant_dungeon_slab`, `guardians_hand`, `energized_core`, `guardian_grimoire`, `giant_sniffers_hoof`, `gold_medal`.
- To keep: `red_gnome_hat_helmet` (Gob summon key), `blue_gnome_hat_helmet` (cosmetic), `gnome_statue` and `golden_gnome_statue` blocks, the Court of Gnomes structure, spawn eggs, and the five sounds in §7.
- If the boss drops are cut, the boss-drop barter needs a new input tag. Gob's loot pools 1, 2 (except diamond), 4, 5 and 6 need replacements, so define a pack-specific tag for both.

## 10. Bugs and quirks to fix or keep deliberately

1. Gnome melee reach `width² + targetWidth` is shorter than vanilla (about 0.98 blocks). It is an MCreator artefact.
2. Barter code runs on the client too, and boss-drop barter overwrites the hand slot. Make it server-only and insert the reward properly.
3. The multiplayer scaling is off by one (1 + 0.667·n instead of 1 + 0.667·(n−1)).
4. The player-death despawn discards the killer, not Gob.
5. The shockwave flattens block states, destroys block-entity contents, ignores bedrock and hardness, and ignores the vanilla `mobGriefing` gamerule (it reads only its own config).
6. Ownerless evoker fangs can damage Gob.
7. The statue's facing resets to NORTH after each summon.
8. There is no cap on royal gnomes from repeated summons, and summoned royal gnomes are not persistent.
9. Gob's `death` animation (5 s) outlasts its removal at 95 ticks.
10. Cave gnomes spawn anywhere in the overworld, in any light and at any height, despite the "cave" name.
