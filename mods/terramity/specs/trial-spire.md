# Trial Spire: behaviour spec (Terramity 0.9.8, Forge 1.20.1, MCreator)

Source: decompiled `net.mcreator.terramity` (SRG names) plus the jar's `assets/terramity` and `data/terramity`. This is a re-implementation spec for NeoForge 1.21.1 + GeckoLib 4. It records what the code does, quirks included. Each quirk is flagged **[quirk]** with a suggested port reading.

Conventions:
- "t+N" means N server ticks after the attack procedure started. Delays use MCreator's `TerramityMod.queueServerWork(N, …)`, a server tick queue.
- Every delayed action uses the **x, y, z captured when the attack started**, unless it says "current position". Explosions, damage boxes and sounds land where the Guardian stood at t+0.
- "box r" means `AABB(center,center).inflate(r)`. That is an axis-aligned cube of half-size r, not a sphere. Entities are sorted nearest-first, and every match is hit.
- Sounds are played server-side at `BlockPos(x,y,z)`, as (volume, pitch). The source is NEUTRAL unless noted.
- Entity attribute SRG to name: f_22279_ movement_speed, f_22276_ max_health, f_22284_ armor, f_22281_ attack_damage, f_22277_ follow_range, f_22278_ knockback_resistance, f_22282_ attack_knockback, f_22280_ flying_speed.
- Some SRG ids were inferred from MCreator's fixed template order and from usage context, not looked up in a mapping table. They are marked *(inferred)*. The damage types: f_268631_ in_fire, f_268671_ fall, f_268565_ explosion, f_268585_ cactus, f_268722_ drown, f_268450_ lightning_bolt, f_268714_ trident, f_268526_ falling_anvil, f_268482_ dragon_breath, f_268493_ wither, f_268641_ wither_skull, f_268515_ magic. The particles: f_123745_ soul_fire_flame, f_123746_ soul, f_123813_ explosion, f_175830_ electric_spark; f_123755_ and f_123762_ are unidentified smoke/cloud-type particles. The effect: MobEffects f_19609_ invisibility.

---

## 1. The structure: `terramity:trial_spire`

### Worldgen
| file | content |
|---|---|
| `worldgen/structure/trial_spire.json` | `minecraft:jigsaw`, start_pool `terramity:trial_spire`, size 1, max_distance_from_center 40, biomes `#terramity:has_structure/trial_spire_biomes`, step `surface_structures`, terrain_adaptation `bury`, start_height absolute **-29**, project_start_to_heightmap `WORLD_SURFACE_WG`, use_expansion_hack false, no spawn_overrides |
| `worldgen/structure_set/trial_spire.json` | random_spread, spread_type **triangular**, spacing **70**, separation **18**, salt **33383232** |
| `worldgen/template_pool/trial_spire.json` | one element `terramity:trial_spire` (single_pool_element, rigid, processors `minecraft:empty`), fallback empty |
| `tags/worldgen/biome/has_structure/trial_spire_biomes.json` | `#minecraft:is_ocean` only |

WORLD_SURFACE_WG counts water, so in an ocean the base sits about 29 blocks below the water surface (base around y 34 at sea level 63). The template is **54 × 133 × 54** (DataVersion 3465), so the top reaches about y 167. The lower part is under water and the upper part is a tower.

### Template `data/terramity/structures/trial_spire.nbt`: what is in it
Coordinates are template-relative (x, y, z).

Main blocks: dungeon_bricks 21267, dungeon_tiles 7944, chiseled_dungeon_block 4735, dungeon_pillar 2894, dungeon_block_slab 1799, dark_dungeon_block 1547, dungeon_block 1459, dungeon_glass 1036, plus dungeon stairs, walls, slabs and cracked/mossy variants. Every dungeon block is **unbreakable** (strength −1, resistance 3 600 000). The exception is **crumbled_dungeon_bricks** (411 placed): hardness 50, resistance **1**, so explosions can break it. Other blocks: sand 2916, water 516, azalea and flowering azalea leaves 507, red_carpet 184, yellow_concrete_powder 309, raw_gold_block 87, gold_block 34, gem blocks (amethyst 5, emerald 4, topaz 4, diamond 3, ruby 3, sapphire 3, lapis 3, daemonium 2, onyx 2), soul_lantern 41, chain 32, iron_bars 8, ladder 15, black_stained_glass 66.

Functional content:
- **Boss arena at the base (y ≈ 2–15).** `terramity:guardians_padlock[facing=south]` at **(27, 6, 11)**. Next to it, the barrel at **(26, 6, 11)** holds **one `terramity:spire_key` in slot 13**, so the first summon is free. 33 `stygian_bud` stand on the y=6 floor (x 15–39, z 12–42). `stygian_blood` fills the basin: 1344 sources at y=2, 92 sources at y=4, and falling columns 16 per layer from y=15 down to y=3. This is the book's "fountain at the base of the spire".
- **Keyhole doors.** 50 `spire_keyhole` blocks in groups. A 2×2 floor hatch at y=30 (x 26–27, z 26–27). 1×2 at (39, 58–59, 22). 2×3 at (26–27, 79–81, 12). 1×2 at (35, 79–80, 23) and at (35, 79–80, 30). 2×3 at (12, 82–84, 26–27). A 3×4 wall at (23, 115–118, 18–20). A 4×4 ceiling hatch at y=125 (x 25–28, z 26–29). One key opens a whole group (see §4.2).
- **Electrified rooms.** 314 `battery` at y=54 under **276 waterlogged `spikes`** at y=55, a flooded room with a charged floor. 13 battery at y=105 under 13 spikes at y=106. 12 more spikes at y=58 (blockstate=1, not over batteries, so uncharged).
- **Lamps.** 234 `soul_lamp` (127 of them at y=101; 52 within the base, y 4–12). The Guardian's phase change swaps soul_lamp to omen_lamp within radius 49, and its death or despawn swaps them back. 4 `omen_lamp` (y 93/95/101) and 8 `accursed_lamp` are static decoration.
- **Other stygian blood.** Pools at y=91–94 (531 per layer; 3 layers flowing, the top layer source) and 427 sources at y=103.
- **Treasure room (y 115–119).** Piles of raw_gold_block, gold_block and yellow_concrete_powder ("mounds of fortune"). A lectern at **(21, 115, 32)** holds the written book "The Final Trial" by Aurukel (2 pages, in the NBT). It tells the reader to go to the fountain at the base and unlock the door to the final trial, and warns that no one has beaten the guardian. Copy the book NBT verbatim from the template.
- **Spawners (8).** All have SpawnCount 4, SpawnRange 4, MinSpawnDelay 200, MaxSpawnDelay 800, MaxNearbyEntities 6, RequiredPlayerRange 16. `terramity:dungeon_effigy` at (23,43,23), (30,43,30), (14,69,29), (31,69,33). `minecraft:stray` at (23,43,30), (30,43,23), (15,60,32), (30,106,30).
- **Pre-placed mobs (45 entities in the template).** 25 `terramity:dungeon_sentry` (PersistenceRequired 0, but they never despawn; see §3.2) and 20 `terramity:dungeon_effigy` (most PersistenceRequired 1). Positions run from y 39 to y 120.
- **Loot containers (32).** All 23 chests (single and double) and 9 barrels carry `LootTable: "terramity:blocks/trial_spire_chest_loot"`. The chests are at y 48, 58, 61, 64, 67, 73, 79, 82 and 116. The barrels are at y 55 (6) and y 94 (3, facing up). The non-loot barrels: (26,6,11) holds the key. **(26,54,20)** holds 14 `minecraft:potion {Potion: long_water_breathing}` in even slots 0–26, for the flooded section. Two spruce wall signs are blank.

The arena has no Guardian in it. The Guardian only appears through the padlock (§4.1).

### Container loot: `loot_tables/blocks/trial_spire_chest_loot.json`
It is filed as a *block* loot table but used as a chest table. In the port, move it to `chests/trial_spire` and repoint the NBT, or keep the id.

| pool | rolls | entries (weight, count) |
|---|---|---|
| 1 | 3–4 | spire_key (1, 1); iridium_chunk (2, 1); iridescent_shard (3, 1); ruby, sapphire, topaz, onyx (3 each, 1); minecraft:diamond (3, 1); daemonium (3, 1); minecraft:quartz (3, 1). Total weight 27 |
| 2 | 5–6 | lost_soul (3, 2–4); fairy_dust (3, 1); dimlite_nugget (3, 1–2); daemonium_chunk (3, 1–2); **terramity:battery** (2, 1); amethyst_shard (3, 1); diamond helmet/chestplate/leggings/boots (1 each, enchant_with_levels 3–4, treasure); netherite_scrap (2, 1); book (3, enchant_with_levels 5, treasure) |
| 3 | 5 | bread, coal, soul_torch, experience_bottle (1 each, 1) |
| 4 | 1 | Accessories, weight 1 each: ring_of_rejuvenation_plus, warp_whistle, rush_ring_plus, leap_ring_plus, tearstone_ring, gravity_gauntlet, divergency_gauntlet, shinobi_sash, sarashi, celestial_brew, acidic_ampoule, stillness_scarf, prismatic_scarf, anxiety_amulet, ancient_stone_mask, power_bracelets, hurricane_belt, anvil_talisman, extremely_thick_oil, scuba_gear, flippers. Also dimlite_nugget (4) |
| 5 | 1 | music_sheet_of_null (1), minecraft:air (22), null_scarf (1) |

`random_sequence` is `terramity:blocks/trial_spire_chest_loot`. Each container gives on average 3.5/27, about 0.13 spire keys.

---

## 2. Trial Guardian: `terramity:trial_guardian` (TrialGuardianEntity)

### Type and registration
- `extends Monster implements GeoEntity`. MobCategory MONSTER. `fireImmune()`. Builder size **2.1 × 2.6**, then `getDimensions()` multiplies by **1.7**, giving an effective **3.57 × 4.42** hitbox. Standing eye height is fixed at **2.5** (it does not scale). Tracking range 48, update interval 3, receives velocity updates.
- Constructor: xpReward **300**, setNoAi(false), step height 0.6, `setPersistenceRequired()`, moveControl = `SlowRotMoveControl`, `noCulling = true`.
- MobType UNDEFINED. `removeWhenFarAway` false. `canChangeDimensions` false.
- Spawn egg `trial_guardian_spawn_egg` (colours −16724788 / −6710887).
- Entity type tag `terramity:hexsafe` (with gundalf, enchanter_merlin, sorceress_circe). This makes it immune to stygian blood and Hexed; instead it is teleported to the nearest player (§5, §6).

**SlowRotMoveControl.** On MOVE_TO, the body turns toward the target at **5 + 5·k degrees per tick**. k grows by 0.1 per moving tick up to 1 and decays by 0.03 when idle, so the turn rate ramps from 5°/tick to 10°/tick (vanilla turns 90°). Jump logic and strafing are as vanilla.

### Attributes (createAttributes)
| attribute | value |
|---|---|
| movement_speed | **0.255** |
| max_health | **800** (then overwritten by config, see below) |
| armor | **9** |
| attack_damage | **30** |
| follow_range | **48** |
| knockback_resistance | **6** (clamps to 1.0) |
| attack_knockback | **2.5** |

**Health scaling at spawn** (`finalizeSpawn` → TrialScalingProcedure):
1. Base max health = config `Trial Guardian Health` (default **800.0**). Set health to max.
2. MultiplayerBossScalingProcedure, if config `Multiplayer Boss Health Scaling` (default true): count non-spectator players in box 32 of the spawn point. scaling = 1 + 0.667·n. If **n > 1**, base max health ×= scaling. Set health to max. Example: 2 players → ×2.334 = 1867 HP.

### Damage immunity (`hurt` override)
It returns false (no damage) if:
1. the source is `in_fire` *(inferred)*;
2. **the direct entity is an `AbstractArrow`**. This is how it is "immune to projectiles": every arrow-type projectile is ignored, including vanilla arrows, spectral arrows, tridents (ThrownTrident extends AbstractArrow) and all Terramity bullets and lasers built on AbstractArrow. Non-arrow projectiles (snowballs, fireballs, wither skulls, potions) are not blocked by this check;
3. the source is `fall` *(inferred)*;
4. the source is `explosion` *(inferred)*. This covers its own explosions and TNT. `player_explosion` is not listed.

Melee and everything else hurts it normally.

### Boss bar
`ServerBossEvent(displayName, WHITE, NOTCHED_12)`, with no darken and no music. Players are added and removed on `startSeenByPlayer`/`stopSeenByPlayer`. Progress = health/max is updated in `customServerAiStep`.

### Synced data (all saved to NBT)
`SHOOT` (unused), `ANIMATION` String (animation trigger), `TEXTURE` String (default `"trial_guardian"`), `DATA_timer` int (default **−20**, the attack clock), `DATA_laser` bool, `DATA_phase2` bool, `DATA_laserTimer` int (unused), `DATA_breath` bool. NBT keys: `Texture`, `Datatimer`, `Datalaser`, `Dataphase2`, `DatalaserTimer`, `Databreath`.

### Goals (priority order)
| prio | selector | goal | gate |
|---|---|---|---|
| 1 | target | `NearestAttackableTargetGoal<Player>(mustSee=false, mustReach=false)` | canUse/canContinue only while **not lasering** (IsNotSpinningConditionProcedure: `!DATA_laser`) |
| 2 | goal | `MeleeAttackGoal(speed 1.4, followEvenIfNotSeen=true)`, attack reach² **16** (4 blocks) | only in **phase 2** (`DATA_phase2`) |
| 3 | goal | `MeleeAttackGoal(speed 1.2, true)`, reach² 16 | only in **phase 1** (`!DATA_phase2`) |
| 4 | target | `HurtByTargetGoal` | only while **not** under the `entity_attacking` effect (DuskrokCanAttackConditionProcedure) |
| 5 | goal | `FloatGoal` | none |

Melee hit = vanilla `doHurtTarget` with 30 damage and knockback 2.5.

### "Busy" lock: effect `terramity:entity_attacking`
Every special attack gives the Guardian `entity_attacking` (hidden, amplifier 10000, no particles) for the attack's length. On apply it does **base movement_speed −= 30**; on removal **+= 30**. The base goes negative and clamps to 0, so the Guardian stands still while attacking. While the effect is active, no new attack is chosen and HurtByTarget is off. **[port]** Use a transient attribute modifier (ADD_MULTIPLIED_TOTAL −1) instead of changing the base value.

### Per-tick logic (`baseTick` → TrialGuardianOnEntityTickUpdateProcedure; runs on both sides)
Each tick, in order:

**A. Attack chooser.** It runs if the target is a LivingEntity, the Guardian has no `entity_attacking`, and health > **15**:
- If `DATA_timer >= 80`: roll `r = uniform[0, 0.6)` and pick by bucket. Each of the six attacks has probability 1/6:

| r ≤ | animation set | procedure |
|---|---|---|
| 0.1 | `laser` | TrialGuardianAttackLaserProcedure |
| 0.2 | `explode` | TrialGuardianAttackExplodeProcedure |
| 0.3 | `teleport` | TrialGuardianAttackTeleportProcedure |
| 0.4 | `summon` | TrialGuardianAttackSummonProcedure |
| 0.5 | `breath` | TrialGuardianAttackBreathProcedure |
| 0.6 | `clap` | TrialGuardianAttackClapProcedure |

- Else `DATA_timer += 1`.
- Each attack sets `DATA_timer` to a fixed value when it ends, so **the gap to the next attack = 80 − that value**. The first attack comes **100 ticks** after spawn (timer starts at −20).

**B. Phase change.** If health ≤ **50% of max**, there is no `entity_attacking`, and `!DATA_phase2`: set `DATA_phase2 = true`, set animation `phase`, run TGPhaseTransitionProcedure (§2 Phase 2). This is checked every tick, so it fires as soon as an ongoing attack ends.

**C. Beam and breath steering**, only while health > 15:
- If `DATA_laser`: yaw += **8°/tick in phase 2, 4°/tick in phase 1**. It keeps pitch and sets body/head/old rotations to match, then fires the laser beam this tick (TGlaserForwardProcedure, below).
- Else if `DATA_breath`: run TGBreathProcedure this tick.
- Else if it has a LivingEntity target: `lookAt(EYES, (target.x, this.getLookAngle().y, target.z))`. **[quirk]** The Y coordinate passed is the look *vector's* y component (between −1 and 1) used as a world Y, so the Guardian pitches toward world y ≈ 0. The vanilla LookControl from MeleeAttackGoal then turns it back toward the target (at most 30°/tick). The pitch frozen into the laser is whatever this left. **Port reading:** face the target horizontally and keep the pitch level (or aim at the target's eye), so the laser sweeps the arena horizontally.

**[quirk]** At ≤ 15 HP the Guardian stops choosing attacks, stops spinning, stops breathing and stops tracking; it only melees. Phase B is not gated by the 15 HP check.

### Attacks (exact numbers)

#### Laser (`laser` animation, 8.84 s)
- t+0: `entity_attacking` **176** ticks. Sound `terramity:stone_slide` (1.0, 0.9).
- t+21: `DATA_laser = true`. Sound `terramity:trail_guardian_laser` (2.0, 0.9). The sound event id really is "trail"; it maps to file `terramity:trial_guardian_laser`.
- t+21 … t+154 (133 ticks): spins 4°/tick (532° total) or 8°/tick in phase 2 (1064°). The NearestAttackableTarget goal is off.
- **Each tick while lasering** (TGlaserForwardProcedure → TGLaserTwoProcedure ×144): d starts at −48 and steps +0.5 for 144 samples, so **d ∈ [−47.5, +24.0]**. The beam runs through the Guardian: 47.5 blocks backward and 24 blocks forward. For each d: `clip(eye, eye + viewVector·d, COLLIDER, Fluid.NONE)`, take the hit **BlockPos** (integer corner; for a miss, the end point's block). The sample point is that BlockPos with y − 1.2. Every entity in box **0.2** around the sample point, except the Guardian itself and any TrialGuardianEntity, takes **30** damage of type `terramity:energy` (attacker = Guardian). One particle `terramity:soul_laser` spawns at each sample (count 1, speed 0.05). Normal invulnerability frames limit repeated hits. Blocks stop the beam.
- t+154: `DATA_laser = false`. Sound stone_slide (1.0, 0.9).
- t+176: `DATA_timer = 35`, so the next attack comes 45 ticks later.

#### Explode (`explode` animation, 4.0 s)
- t+0: `entity_attacking` 80. Sound stone_slide (1.0, 0.9).
- t+15: every LivingEntity except the Guardian in box **20** gets **`trembling` 50 ticks, amplifier 0** in phase 1, or **`tremor` 50 ticks** in phase 2. Sound `terramity:trial_guardian_alarm` (2.0, 0.9), file `terramity:explode_alarm`.
- t+60:
  - **Phase 1:** particles STYGIAN_PARTICLE ×35 (spread 0, speed 0.2) and explosion ×80 (spread 4, speed 0.2) at y + 1.8. Every entity except the Guardian in box **2.0** takes **36** `explosion` damage (attacker = Guardian) and gets **Hexed 1 tick**. Then, if the Guardian is still alive (health > 0), `level.explode(null, x, y, z, power 6, ExplosionInteraction.TNT)`.
  - **Phase 2:** STYGIAN ×65 (speed 0.25) and explosion ×120 (spread 5). Box **2.5**: **42** explosion damage plus Hexed 1 tick. Then explosion **power 7**, TNT interaction, with **no alive check**.
  - The explosion breaks blocks: TNT interaction does not check the mod's MobGriefing config. Only non-dungeon blocks (crumbled bricks, sand, leaves, glass panes) can break.
  - Hexed for 1 tick expires next tick. On a player that **halves current health** (§6).
- t+80: `DATA_timer = −10`, so the next attack comes 90 ticks later.

#### Teleport slam (`teleport` animation, 2.84 s)
- t+0: `entity_attacking` 55. Sound stone_slide (1.0, 0.9). setNoGravity(true), velocity (0, **0.15**, 0): it rises.
- t+20: velocity 0. Invisibility for **7** ticks (no particles).
- t+22: STYGIAN ×40 and soul_fire_flame ×40 at current pos + (0, 3, 0), speed uniform 0.15–0.3. **SetPosTrialGuardianProcedure:** teleport to the **nearest entity of any kind in box 32 of the start position that is not a TrialGuardianEntity**, at that entity's (x, **y + 6**, z). **[quirk]** It can pick an item, an XP orb, an effigy or a soul. Port reading: nearest player, else the current target. Sound `entity.enderman.teleport` (2.0, 1.0, HOSTILE) at the *start* position.
- t+28: setNoGravity(false), velocity (0, −0.1, 0).
- t+42: at the **current** position, every entity except itself in box **3** takes **40** `explosion` damage (attacker = Guardian). Sound `block.anvil.land` (2.0, 1.0, HOSTILE). ThreeByThreeBreakProcedure spawns block-break particles (levelEvent 2001) of the block at the Guardian's feet on a 3×3 pattern; **it breaks nothing**. **[quirk]** The pattern repeats (x+1, z−1) and misses (x−1, z+1).
- t+55: `DATA_timer = 40`, so the next attack comes 40 ticks later.

#### Summon effigies (`summon` animation, 2.36 s)
- t+0: `entity_attacking` 47.
- t+14: sound stone_slide (1.0, 0.9).
- t+28: sound `terramity:ascendedbottom` (1.0, 0.9). Spawn point P = block hit by `clip(eye, eye + view·2.0, OUTLINE)`, taking its x, z and the Guardian's **start y**.
  - **Phase 1:** one `dungeon_effigy` at P.
  - **Phase 2:** two effigies at P + (uniform ±1, 0, uniform ±1), each with its own particle burst, then one at P.
  - Spawn = `EntityType.spawn(level, BlockPos, MOB_SUMMONED)`, copying the Guardian's yaw and pitch, velocity 0. Particles soul_fire_flame ×60 at P + (0, 1, 0), spread (0.5, 0, 0.5), speed 0.2.
- t+47: `DATA_timer = 0`, so the next attack comes 80 ticks later.

#### Breath (`breath` animation, 3.04 s)
- t+0: `entity_attacking` 60. Sound stone_slide (1.0, 0.9).
- t+20: `DATA_breath = true`. Sound `terramity:trial_guardian_scream` (2.0, 0.9). **Every LivingEntity in box 20, the Guardian included, gets `trembling` 30 ticks** (no particles).
- **Each tick while breathing** (TGBreathProcedure): 12 STYGIAN particles via `level.addParticle`, which shows only on the client tick. They spawn at (x ± 0.3, y + 1.2, z ± 0.3) with velocity ((lookX ± 0.3)·0.3, ±0.1, (lookZ ± 0.3)·0.3). Then 6 hit spheres at d = 0.5, 1.0 … 3.0 along `clip(eye, eye + view·d, COLLIDER)` hit BlockPos, each a box of radius **(0.75·d + 0.5)/2** (0.44 → 1.38). Every entity hit except a TrialGuardianEntity takes **10** `terramity:blood_boiling` damage (attacker = Guardian). If the target is not already Hexed, it gets **Hexed 10 ticks** (so a hit player loses half their health 10 ticks later).
- t+50: `DATA_breath = false`. Sound stone_slide.
- t+60: `DATA_timer = 50`, so the next attack comes 30 ticks later.
- Range is only about 3 blocks from the eye, so the breath barely reaches past the 3.57-wide hitbox. **[port]** Consider scaling it to the visual.

#### Clap → Stygian Souls (`clap` animation, 2.4 s)
- t+0: `entity_attacking` 40.
- t+10: sound stone_slide (1.0, 0.9).
- t+30: sound `terramity:clap` (2.0, 0.9). It runs `summon terramity:stygian_soul` **2 times (phase 1) or 3 times (phase 2)** at the start position + (±1, 5.8 ± 1, ±1), each offset uniform. STYGIAN ×60 at (x, y + 5.8, z), spread (0.5, 0, 0.5), speed 0.2. Stygian Soul: §3.3.
- t+40: `DATA_timer = 30`, so the next attack comes 50 ticks later.

### Phase 2 (TGPhaseTransitionProcedure, `phase` animation, 4.28 s)
Trigger: HP ≤ 50% (tick logic B). Once only, latched by `DATA_phase2`.
- t+0: `entity_attacking` **85** ticks, amplifier 0.
- t+14: sound `terramity:trial_guardian_knuckles` (2.0, 1.0), file `pop_knuckles`.
- t+34: knuckles (2.0, 0.95).
- t+52: scream (2.0, 1.0). Every LivingEntity except the Guardian in box 20 gets **`tremor` 50 ticks**.
- t+54: sound `block.glass.break` (2.0, 1.0). Every `soul_lamp` in the **sphere r = 49** around the trigger position becomes `omen_lamp` (flags 3). **Texture → `trial_guardian_2`**. The glow layer keeps `trial_guardian_e.png`; `trial_guardian_2_e.png` ships but nothing references it, so the port can use it.

Phase 2 changes:
- Melee chase speed 1.4 instead of 1.2.
- Laser spins 8°/tick.
- Explode gives tremor, 42 damage in box 2.5 and power 7.
- Summon makes 3 effigies.
- Clap makes 3 souls.

### Death
- Hurt sound `entity.iron_golem.hurt`, death sound `entity.iron_golem.death`. No ambient sound.
- `tickDeath`: deathTime++. At **84** it is removed (KILLED), plays the poof, then runs TrialGuardianDeathTimeIsReachedProcedure at its position:
  - particles soul_fire_flame ×75, soul ×75 and STYGIAN ×75 (spread 1, speed 0.1);
  - sounds `terramity:ascendedbottom` (1, 1) and `block.glass.break` (1, 1);
  - every **omen_lamp** in sphere r = 49 reverts to **soul_lamp**.
- The renderer's `getDeathMaxRotation` returns 0, so it does not tip over. The "death" animation (4.24 s ≈ 85 ticks) plays.

### Despawn on player death (TrialGuardianDespawnProcedure, LivingDeathEvent)
If config `Can Bosses Despawn` (default true) and the dying entity is a Player: for each TrialGuardianEntity in box 24 of the death position, after 20 ticks, if that player entity's health is still ≤ 0 (always true for the old entity), run TrialGuardianDespawnTwoProcedure at the death position and discard the Guardian (no drops, no XP). DespawnTwo plays ascendedbottom (1, 1), plays glass.break (1, 1) and reverts omen_lamp to soul_lamp in sphere r = 49 around the death position.

### Drops (`loot_tables/entities/trial_guardian.json`) and XP 300
| pool | rolls | entries |
|---|---|---|
| 1 | 1 | one of: chthonic_cursemark, guardians_hand, giant_dungeon_slab, energized_core, guardian_grimoire (weight 1 each) |
| 2 | 1 | lost_soul ×10–12 |
| 3 | 1 | spiteful_soul ×7–9 |
| 4 | 1 | dimlite_nugget ×6–9 |
| 5 | 1 | one of: hellspec / conductite / void _upgrade_smithing_template |
| 6 | 1 | **perish_staff** (guaranteed) |
| 7 | 1 | **spire_key** (guaranteed) |
| 8 | 1 | music_sheet_of_the_trial_guardian (guaranteed) |

### GeckoLib
- Model `geo/trial_guardian.geo.json` (128×128). Bones: boss, head, skull, jaw, top, leftHand, leftFingers, leftJoints, leftThumb, LTjoint, rightHand, rightThumb, RTjoint, rightFingers, rightJoints, laser. The hands are part of this model; they are not TGHand entities.
- Animations `animations/trial_guardian.animation.json`:

| name | length | loop |
|---|---|---|
| idle | 2.4 s | loop |
| walk | 2.4 s | loop |
| attack | 0.44 s | once |
| phase | 4.28 s | once |
| breath | 3.04 s | once |
| clap | 2.4 s | once |
| summon | 2.36 s | once |
| explode | 4.0 s | once |
| death | 4.24 s | once |
| laser | 8.84 s | once (= 176.8 ticks, the 176-tick busy window) |
| teleport | 2.84 s | once |

- Textures `textures/entities/trial_guardian.png` (phase 1) and `trial_guardian_2.png` (phase 2), chosen by the TEXTURE data. Emissive layer `trial_guardian_e.png` via `RenderType.eyes`, full bright, always. Base render type `entityTranslucent`. Render scale **1.7**, shadow radius 1.0.
- Model `setCustomAnimations`: bone `head` rotX = headPitch, rotY = netHeadYaw.
- Three controllers, all with 0 transition ticks:
  - `movement`: when no procedure animation is playing, loop `walk` if moving (or |limbSwingAmount| ≥ 0.15); else play `death` if dead, else loop `idle`.
  - `attacking`: when the swing starts (`getAttackAnim > 0`, reset after 7 ticks), play `attack` once.
  - `procedure`: plays the synced procedure animation once, then resets.
- Sync path: server `setAnimation(name)` writes the `ANIMATION` data. EntityAnimationFactory (LivingTickEvent) copies a non-"undefined" value into the client field `animationprocedure` and resets the data to "undefined". **[port]** Use GeckoLib 4 triggerable animations (`triggerAnim("procedure", name)`) instead.

---

## 3. Minions and summons

### 3.1 Dungeon Effigy: `terramity:dungeon_effigy`
- `Monster`, GeoEntity, MONSTER, fireImmune. Builder **1.1 × 1.8**; getDimensions ×**1.1** gives **1.21 × 1.98**. Tracking 64, interval 3. xpReward **50**. Persistence required (constructor), never despawns. MobType UNDEFINED. Step height 0.6.
- Attributes: speed **0.29**, health **30**, armor **20**, damage **20**, follow **32**, knockback resistance **0.4**, attack knockback **2.0**.
- Immune to: `in_fire` *(inferred)*, ThrownPotion and AreaEffectCloud direct entities, `drown` *(inferred)*. It *is* hurt by explosion, including its own Soulshot splash.
- Goals:
  - target 1: `NearestAttackableTargetGoal<Player>(false, false)`;
  - goal 2: `MeleeAttackGoal(1.2, true)` with reach² **4.41** (2.1 blocks);
  - target 3: `HurtByTargetGoal`.
- Sounds: step `entity.iron_golem.step` (0.15, 1), hurt `entity.iron_golem.hurt`, death `entity.iron_golem.death`.
- **Tick** (DungeonEffigyOnEntityTickUpdateProcedure), only while the target is a **Player**:
  - lookAt(EYES, target.x, look-vector y **[same quirk]**, target.z), and sync body/head yaw;
  - if it has `entity_attacking`, stop;
  - if `DATA_timer ≥ 80` and the 3D distance to the target is **< 7** and health > 0: animation `slam` and DungeonEffigySlamProcedure;
  - else `DATA_timer++` (it keeps counting past 80 while the target is far).
- **Slam** (DungeonEffigySlamProcedure, animation `slam` 1.28 s):
  - t+0: `entity_attacking` **26**. Sound stone_slide (1.0, 0.9).
  - t+8, if alive:
    - fire **3 `soulshot_projectile_projectile`** from (x, y + 2, z) with `shoot(0, 4, 0, velocity 0.66, inaccuracy 30)`. That is straight up with wide scatter, so they rain down around it. Each is an AbstractArrow with owner = effigy, baseDamage **16**, knockback 1, silent;
    - sound `block.anvil.land` (0.8, 0.8);
    - particle f_123755_ ×60 at y + 0.1, spread (1.66, 0, 1.66), speed 0.05;
    - every LivingEntity that is **on the ground**, not a DungeonEffigy, in box **2.5** around (x, y − 1.5, z) gets velocity y = **0.6** (horizontal velocity kept) and **36** `explosion` damage (no attacker);
    - `DATA_timer = 0`;
    - ThreeByThreeBreak particles at y − 1.
- **Soulshot projectile** (SoulshotProjectileProjectileEntity, AbstractArrow, item sprite `dimlite_round_projectile`):
  - each flying tick: soul_fire_flame ×2 (speed 0.033);
  - on entity *or* block hit: every entity in box **1.0** around the hit point is **set on fire 6 s** and takes **5** `explosion` damage. Then soul_fire_flame ×100 (speed 0.1), sound `block.soul_soil.break` (2.0, 1.0, HOSTILE), and the projectile is discarded;
  - the direct arrow hit also deals vanilla arrow damage = ceil(speed × 16);
  - after hitting a living entity it decrements that entity's stuck-arrow count. Removed once in ground.
- Death: deathTime **30**, then removed and DuskrokDeathTimeIsReachedProcedure: soul_fire_flame ×75, soul ×75 (spread 1, speed 0.1), sound ascendedbottom (1, 1).
- Spawning: there are **no natural biome spawns**. Effigies come from the 4 spire spawners, 20 pre-placed in the template, and Guardian summons. Spawn egg colours −3355444 / −16711681.
- Drops: pool 1 lost_soul ×2–3. Pool 2 one of daemonium_chunk ×0–2 (weight 13) or **spire_key** (weight 2), so 2/15 ≈ 13% chance of a key.
- GeckoLib:
  - `geo/dungeon_effigy.geo.json` (128×128; bones feller, top, hammer, arm). Texture `dungeon_effigy.png`; emissive `dungeon_effigy_e.png` (eyes layer).
  - Render scale **0.8**, shadow 0.5, entityTranslucent.
  - Animations: idle (loop), walk 0.76 s loop, death 1.52 s, attack 0.48 s, slam 1.28 s. The controllers match the Guardian's (movement / attacking / procedure, 0 transition).

### 3.2 Dungeon Sentry: `terramity:dungeon_sentry`
- `Monster` built on MCreator's "water mob" template. MobCategory **MISC**. Size **0.9 × 1.0**, eye height **1.0**. Tracking 32, interval 3. xpReward **10**. Persistence required, never despawns.
- `canBreatheUnderwater` true, `isPushedByFluid` false, `isPushable` false, no push, `checkSpawnObstruction` = isUnobstructed, WaterBoundPathNavigation, BlockPathTypes.WATER malus 0. It uses a custom swim MoveControl (+0.005 y drift in water) but speed is 0. **It is a stationary turret** that works in or out of water.
- Attributes: speed **0**, health **45**, armor **10**, damage 1 (unused), follow **10**, knockback resistance **500** (clamps to 1), swim_speed 0.
- Immune only to ThrownPotion and AreaEffectCloud direct entities.
- Goals:
  - goal 1: `LookAtPlayerGoal(Player, 10)`;
  - target 2: `NearestAttackableTargetGoal<Player>(mustSee=true, false)`;
  - goal 3: `RandomLookAroundGoal`.
- Sounds: hurt and death `terramity:ting`. Shot `terramity:laser` (1, 1). Wake `terramity:turret_start` (1, 1).
- **Tick** (DungeonSentryOnEntityTickUpdateProcedure). If the target is a Player:
  - persistentData `timer` += 1, and lookAt(EYES, target.x, target.y + 1.0, target.z);
  - when `timer % 15 == 0 && timer > 35` (first shot at tick 45, then every **15 ticks**): sound laser, then spawn a `soul_laser_projectile` at (x, y + 1, z) with `shoot(lookVector, velocity 4.0, inaccuracy 0)`. Owner = sentry, baseDamage **5**, knockback 0, silent;
  - when `timer == 1`: sound turret_start.
  - With no Player target, `timer = 0`.
- **Soul laser projectile** (SoulLaserProjectileEntity, AbstractArrow, sprite `dimlite_round_projectile`):
  - every tick sets noGravity(true), and it is discarded **120 ticks** after the first tick (queued);
  - on entity hit it sets the victim's `invulnerableTime = 0`, so rapid hits stack;
  - vanilla arrow damage = ceil(4.0 × 5) = **20 per hit**;
  - discarded once in ground.
- Death: deathTime **1**, then removed and DuskrokDeathTimeIsReached particles and sound (as for the effigy).
- Spawning: there are **no natural spawns**. 25 sentries are placed in the template. Spawn egg colours −3355444 / −16724788.
- Drops: pool 1 one of dimlite_nugget ×0–2 (weight 13) or **spire_key** (weight 2). Pool 2 lost_soul ×2–3.
- GeckoLib: `geo/dungeon_sentry.geo.json` (64×64; bones bb_main, head). Texture `dungeon_sentry.png`; emissive `dungeon_sentry_e.png`. Render scale 1.0, shadow 0. Animation `idle` (loop). The model rotates bone `head` by head pitch and yaw. Controllers `movement` and `procedure`, 4 transition ticks.

### 3.3 Stygian Soul: `terramity:stygian_soul` (spawned by Clap)
- `Monster`, flying: FlyingMoveControl(10, true), FlyingPathNavigation, always noGravity, no fall damage, no fall check. MONSTER. Size **0.7 × 0.7**. Tracking 50. xpReward 0. Persistence required. **No AI goals.** Passenger offset +5 (irrelevant).
- Attributes: speed 0.2, health **4**, armor 0, damage 0, follow 50, flying_speed 0.2.
- Not immune to anything: arrows kill it.
- `finalizeSpawn`: lookAt the nearest player within box 48.
- Tick (StygianSoulEntityTickProcedure):
  - persistentData `timer` += 1;
  - find the nearest entity in box 32 that is a LivingEntity, not a creative or spectator player, and not TrialGuardian, SorceressCirce, EnchanterMerlin, Conjurling or StygianSoul. Set velocity = (target − self) × **0.05** (homing that slows on approach) and setTarget(it). **[quirk]** It can home on effigies and sentries. Port reading: players only;
  - look at the target;
  - at `timer ≥ 150` it bursts: STYGIAN ×30 (speed 0.1), then discard.
- **Player touch** (`playerTouch` → StygianSoulPlayerCollidesWithThisEntityProcedure): the player takes **36** `terramity:blood_boiling` damage and **Hexed 20 ticks**. Then the STYGIAN burst and the soul is discarded. Only players trigger it.
- Hurt and death sound `particle.soul_escape`. Death at deathTime 1: STYGIAN ×25 at y + 0.66.
- GeckoLib: `geo/stygian_soul.geo.json` (32×32; bone head), texture `stygian_soul.png`, animation `idle` 7.52 s loop.

### 3.4 Trial Guardian's Hand: `terramity:tg_hand` (TGHandEntity)
**Important:** the boss never spawns this entity. It is spawned only by the **Guardian Grimoire** (a weapon dropped by the Guardian, cut content) and by its spawn egg `tg_hand_spawn_egg`. It is a player-cast spinning laser turret.
- `Monster`, MONSTER, fireImmune. Size **2.0 × 2.0** (getDimensions ×1.0); default eye height (0.85 × 2 = 1.7). Tracking 64, interval 3. xpReward 0. **setNoAi(true)**. Persistence required. FlyingMoveControl and FlyingPathNavigation, always noGravity. Not pushable, does not push, no fall damage or check.
- Attributes: speed 0, health **200**, armor **4**, damage 0, follow 0, flying_speed 0.
- Immune to: in_fire, AbstractArrow direct, **Player direct (melee)**, potions/clouds, fall, cactus, drown, lightning, explosion, trident, anvil, dragon breath, wither, wither skull. All *(inferred)* except the entity-class checks. It is effectively invulnerable and timed.
- `finalizeSpawn` (TGHandOnInitialEntitySpawnProcedure): soul_fire_flame ×75 at y + 1.2 (speed 0.2), sound ascendedbottom (2.0, 1.0).
- Tick (TGHandOnEntityTickUpdateProcedure):
  - `DATA_timer++`; yaw += **4°/tick** (pitch kept);
  - if timer > **100**: spawn effect again, then discard;
  - else if timer < **85**: laser. d steps 1.5, 2.0 … 51.0 (100 samples, +0.5 each). For each, take the `clip(eye, eye + view·d, COLLIDER)` hit BlockPos + (0, **0.4**, 0). Every entity in box **0.225** except the hand itself takes **32** `terramity:energy` damage (attacker = hand). **It hits its caster too** (the item tooltip says so). One SOUL_LASER particle per sample (speed 0.05).
- Death: deathTime 1, then removed.
- GeckoLib: `geo/tg_hand.geo.json` (128×128; bones head, bone, laser). Texture data default `"trial_guardian"`, so it shares **`trial_guardian.png`**. Emissive `trial_guardian_e.png`. Render scale **1.8**, shadow 0.5. Animation `idle` 7.88 s loop. Controllers movement and procedure, 4 transition ticks.
- Guardian Grimoire (for reference, cut): stack 1, RARE. Right-click: NBT `geckoAnim = "tome_use"`, cooldown **200**, sound `terramity:tomeuse` (0.35, 1.0). At t+10 it spawns a TG Hand at BlockPos(x and z of the 3.5-block view clip, **y of the 5.0-block view clip**) with velocity 0, and plays `terramity:tg_hand_laser` (2.0, 1.0).

---

## 4. Blocks and the summon sequence

### 4.1 Guardian's Padlock: `terramity:guardians_padlock` (GuardiansPadlockBlock)
- Properties: instrument BASEDRUM, sound STONE *(SoundType f_56742_, inferred)*, strength **−1 / 3 600 000** (unbreakable, blast-proof), requiresCorrectTool, noOcclusion, not a redstone conductor. `propagatesSkylightDown` true, lightBlock 0. Visual shape empty. Tagged `minecraft:mineable/pickaxe`.
- State: `facing` (horizontal; placement = opposite of the player's facing). Rotate and mirror are supported.
- Outline/collision shape (pixels) for NORTH:
  - body (0, 0, 3)–(16, 14, 13);
  - shackle posts (11, 14, 6)–(14, 20, 10) and (2, 14, 6)–(5, 20, 10);
  - top bar (5, 18, 6)–(11, 20, 10).
- SOUTH and default use the same boxes with the posts listed in the other order. EAST/WEST: body (3, 0, 0)–(13, 14, 16), posts (6, 14, 11)–(10, 20, 14) and (6, 14, 2)–(10, 20, 5), bar (6, 18, 5)–(10, 20, 11). The shape is 20 px tall.
- Model `custom/guardians_padlock` (cutout), texture `block/guardians_padlock`. The loot table drops itself (it is unbreakable anyway).
- **Use** (GuardiansPadlockOnBlockRightClickedProcedure). It returns SUCCESS on both sides:
  1. If neither the main hand nor the off hand holds `spire_key`: action-bar message `§cRequires spire key to summon guardian!`. Stop.
  2. Remove **one** spire_key from the player's inventory (`clearOrCountMatchingItems(item == spire_key, 1)`, any slot).
  3. Sound `terramity:unlock` (1.5, 0.9).
  4. For every Player in box **32**: `/title @s title "§3§l§oTrial Guardian"` and `/title @s subtitle "§7§lBulwark of the spire"`. **[port]** Send title packets directly.
  5. **t+25:** spawn `trial_guardian` via `EntityType.spawn(BlockPos(x, y + 10, z), MOB_SUMMONED)`, so it appears 10 blocks above the padlock, centred. Velocity 0. Sound `terramity:hexed` (3.0, 0.9) at y + 10. soul_fire_flame ×60 at (x, y + 10, z), spread (0.5, 0, 0.5), speed 0.2.
  - The padlock is **not consumed**, and nothing checks whether a Guardian is already alive. Every key used summons another Guardian. **[port]** Consider a one-alive check.

### 4.2 Spire Keyhole: `terramity:spire_keyhole` (SpireKeyholeBlock)
- A full cube. Strength **−1 / 3 600 000**, BASEDRUM, STONE sound, requiresCorrectTool, lightBlock 15. Model `cube_all` with texture `block/dungeon_keyhole`. The loot table drops itself (survives_explosion). Tagged pickaxe.
- **Use** (SpireKeyholeOnBlockRightClickedProcedure). It returns SUCCESS:
  1. No key in either hand: action bar `§cRequires spire key to unlock!`.
  2. Otherwise remove one spire_key from the inventory, and play sound `terramity:unlock` (1.5, **1.0**).
  3. **t+15** (KeyholeBreakProcedure): scan offsets **−4 … +3** on each axis (an 8×8×8 box with the clicked block at local (4, 4, 4)). Every `spire_keyhole` found gets block-break particles (levelEvent 2001) and is set to **air** (flags 3, no drops). The whole door group opens at once.

### 4.3 Spikes: `terramity:spikes` (SpikesBlock, SimpleWaterloggedBlock)
- Properties: METAL sound *(f_56743_, inferred)*, strength **1.5 / 6**, requiresCorrectTool (pickaxe), **speedFactor 0.4**, **jumpFactor 0.5**, noOcclusion, not a redstone conductor. Light **4 when blockstate = 2**, else 0. lightBlock 0. Skylight passes when not waterlogged.
- States: `blockstate` int **0–2** (0 = item default; 1 = unpowered; 2 = charged) and `waterlogged`. Placement sets waterlogged from the fluid. updateShape schedules a water tick when waterlogged.
- Shape (outline and collision): a **1-pixel plate** (0, 0, 0)–(16, 1, 16) in every state. Visual shape empty.
- Models: blockstate 0 and 1 → `custom/spikes` with texture `spikes`. Blockstate 2 → `custom/spikes_charged` with texture `spikes_charged`. Both solid render type.
- **Ticking:** `onPlace` schedules a tick in 3. Each scheduled tick (SpikesUpdateTickProcedure) re-schedules 3 more, so it **ticks every 3 ticks forever**. Each tick:
  - if blockstate == 2: with probability **0.0033**, sound `terramity:buzz` (0.33, uniform 0.9–1.1, BLOCKS); always 1 `terramity:electric_shock_particle` at (x + 0.2…0.8, y + 0.1, z + 0.2…0.8), spread (0, 0.1, 0), speed 0.05;
  - then **blockstate = 2 if the block below is `terramity:battery`, else 1**.
- `neighborChanged` (SpikesNeighbourBlockChangesProcedure): if a battery is below, set blockstate = 2 immediately. It never sets 1 here; the next tick does.
- **entityInside** (SpikesEntityWalksOnTheBlockProcedure), LivingEntity only:
  - blockstate 2: **2** damage `terramity:electric_shock` (no attacker). If the entity lacks `electric_shock_effect`, it gets that effect for **40 ticks**;
  - otherwise: **1** damage of `DamageTypes.f_268669_`, an unidentified vanilla no-attacker type. **[port]** Use `minecraft:cactus` or a `terramity:spikes` type.
  - This applies every tick the entity overlaps the block cell (subject to i-frames).
- Recipe `spikes_recipe`: rows iron_nugget ×3 / iron_ingot ×3 / stone ×3, giving 4 spikes. The loot table drops itself.

**Electric Shock effect** (`terramity:electric_shock_effect`, HARMFUL, colour −13261):
- On apply: a timed loop of **duration/10** iterations every **10** ticks, while alive. Each iteration plays sound `terramity:electric_shock` (1, 0.85–1.15) and deals **2** `electric_shock` damage, then sets `invulnerableTime = 4`. A 40-tick shock gives 4 zaps (8 damage).
- Each tick: 50% chance of 2 electric_shock particles, else 1 electric_spark. Plus the Tremor jitter (yaw and pitch ±0.2° per tick).

### 4.4 Battery: `terramity:battery` (BatteryBlock)
- **Role in the spire:** it is the power source that charges spikes. Spikes check only "block directly below is battery". Redstone power is irrelevant to the spikes. The spire has two charged-spike floors (y = 54/55 flooded room, y = 105/106). Batteries also appear in the chest loot (pool 2, weight 2).
- Properties: METAL sound, strength **1.5 / 6** (no requiresCorrectTool), full cube, lightBlock 15. `facing` horizontal (placement opposite the player). Rotate and mirror supported. **isSignalSource true, getSignal = 15 on every side**, so it also works as a redstone block.
- Tooltip lang `block.terramity.battery.description_0`: "§7Place under spikes to electrically charge them".
- Model: cube with down `battery_bottom`, up `battery_top`, north `battery_side_marked`, east/south `battery_side`, west `battery_side_alt`, particle `battery_bottom`. Rotated by facing.
- Recipe: copper_ingot ×3 / electronic_scrap ×3 / iron_ingot, redstone_block, iron_ingot. **electronic_scrap is a Terramity item**; substitute it. The loot table drops itself. Tagged pickaxe.

### 4.5 Stygian Blood: fluid `terramity:stygian_blood` / `flowing_stygian_blood`, block `terramity:stygian_blood`, bucket `stygian_blood_bucket`
- FluidType:
  - canSwim false, canDrown false, pathType LAVA, adjacentPathType null;
  - motionScale **0.014**, lightLevel **5**, density **8000**, viscosity **8000**, temperature **5772**;
  - bucket fill sound `SoundEvents.f_11781_` (likely bucket fill lava), bucket empty `item.bucket.empty_lava`, vaporize `f_11937_`;
  - client: still `terramity:block/stygian_blood_still`, flow `…_flow` (both animated, with mcmeta), overlay `textures/stygian_blood_overlay.png`, fog colour **(0.4, 0, 0)**, fog shape SPHERE, start 0, end **8**. Translucent render layer.
- Flowing fluid: tickRate **20**, levelDecreasePerBlock **2** (spreads about 4 blocks), explosionResistance 100.
- Block (LiquidBlock): mapColor FIRE *(f_283913_, inferred)*, strength 100, hasPostProcess, emissive, light 5, noCollision, noLootTable, liquid, replaceable, pushReaction DESTROY, sound EMPTY.
  - Scheduled tick **every tick** (onPlace and tick re-schedule 1). StygianBloodUpdateTick: if the block above is air, with probability **0.0025** emit 1 STYGIAN particle at y + 1 (speed 0.02). **[port]** Use `animateTick` on the client instead of a per-tick server tick.
- **entityInside** (StygianBloodMobplayerCollidesBlockProcedure). Skip creative players, `UnholyBeamEntity`, and entities already **Hexed**. Then:
  - If LivingEntity and StygianSafetyCheck passes (it fails for a wearer of curio `stygian_safety_talisman`, for an entity with effect `terramity:immunity`, and for the `#terramity:hexsafe` tag): **Hexed 10 ticks** and **2** `terramity:blood_boiling` damage.
  - Else, if it is not a player, is `#terramity:hexsafe` (the Trial Guardian, for example), and a player is in box 32: sound hexed (2.0, 0.9–1.1) and **teleport to the nearest player's position**. This is the anti-cheese that stops the boss sitting in the blood.
  - Item entities: an enchantable item with no `Enchantments.f_44963_` gets that enchantment at level 1. f_44963_ is a vanilla curse; context suggests Curse of Vanishing, since f_44975_ = Binding. black_matter → empty_essence ×count; music_sheet_of_life → music_sheet_of_destruction ×count; a vanilla 1.17-era block item (Blocks.f_152551_) → moonstone_rock ×count. Each transmute plays the hexed sound and spawns items with pickup delay 10. These transmutations belong to cut content; only the curse part matters.
- Damage type `terramity:blood_boiling`: exhaustion 0.1, scaling never, effects `burning`.

### 4.6 Stygian Bud: `terramity:stygian_bud` (StygianBudBlock), decoration in the arena
- Properties: STONE sound, strength **1.0 / 6**, requiresCorrectTool (pickaxe), light **4**, emissive and hasPostProcess, **noCollision**, noOcclusion, pushReaction DESTROY, not a conductor. Flag `m_278183_`, probably ignitedByLava. Skylight passes, lightBlock 0, visual shape empty.
- Outline (0, 0, 0)–(14, 10, 14). **[quirk]** It is not centred; port as (1, 0, 1)–(15, 10, 15).
- `canSurvive`: the block below must be solid/occluding (`BlockState.m_60815_`). updateShape turns it to air if not.
- Model `block/cross`, texture `stygian_bud`, cutout. The loot table drops itself. In tag `terramity:wizards_safe` and pickaxe. **It has no other behaviour.** 33 are placed on the arena floor.

### 4.7 Lamps involved in the fight
`soul_lamp`, `omen_lamp` and `accursed_lamp` share the same properties: GLASS sound *(f_56744_, inferred)*, strength **2.0 / 999**, light **12**, lightBlock 4. They have no behaviour of their own. Phase 2 turns soul to omen (r 49); death or despawn turns omen to soul. Recipes: soul_lamp = lost_soul ×4 around glowstone; omen_lamp = spiteful_soul ×4 around glowstone. All drop themselves.

---

## 5. Items

### Spire Key: `terramity:spire_key` (SpireKeyItem)
A plain `Item`, stack **1**, Rarity COMMON, no behaviour, `item/generated` with texture `item/spire_key`. It is consumed by the padlock (summon) and by keyholes (open one door group).

Sources:
- the barrel beside the padlock (1);
- spire containers (pool 1 weight 1/27, rolls 3–4);
- Dungeon Effigy and Dungeon Sentry drops (2/15 each);
- the Trial Guardian (guaranteed 1, so the fight can be repeated).

### Perish Staff: `terramity:perish_staff` (PerishStaffItem), guaranteed Guardian drop. **Gear; probably cut.**
- `Item implements GeoItem`. Durability **1051**, **fireResistant**, Rarity COMMON. Tooltip "§7Decays bedrock, allowing it to be mined".
- GeckoLib item: `geo/perish_staff.geo.json` (64×64; bones bone, bone2), `animations/perish_staff.animation.json` `idle` 5.52 s loop, texture `item/perish_staff.png`, display `displaysettings/perish_staff.item`.
- **useOn** a block (PerishStaffRightclickedProcedure), when the target state is solid/occluding:
  - **`minecraft:bedrock` → `terramity:decayed_bedrock`**. Matching block-state properties are copied; bedrock has none;
  - `terramity:bedrock_black_matter_ore` → `terramity:decayed_black_matter_ore`. This is a cut ore;
  - in either case: cooldown **100** ticks × QuickerCooling enchantment factor (that enchantment is cut, so use 100); swing the hand holding it; STYGIAN ×10 at the block centre (spread 0.25); sound `terramity:transmute` (1.0, 0.8–1.0, BLOCKS).
- Then, **on every useOn, even on non-bedrock blocks**, if the player is not creative: hurt the stack by 1 (unbreaking applies) and break it at 0. **[quirk]** It loses durability even when nothing happened.
- `terramity:decayed_bedrock`: BASEDRUM, strength **30 / 500**, requiresCorrectTool, sound `SoundType.f_56717_`, lightBlock 15, canSustainPlant true. Loot: without silk touch, `decayed_bedrock_dust` ×1 with fortune `ore_drops`; with silk touch, `decayed_bedrock`. It feeds recipes `bedrock_recipe`, `decayed_bedrock_recipe` and several gear recipes.
- This is the "lets players mine bedrock" mechanic: bedrock becomes a 30-hardness block that can be mined and yields dust.

---

## 6. Status effects used by the fight

| effect id | category / visibility | behaviour |
|---|---|---|
| `terramity:entity_attacking` | NEUTRAL, hidden from GUI | busy lock: base movement_speed −30 on apply, +30 on removal (§2) |
| `terramity:hexed` | HARMFUL, colour −39322 | **On expiry or removal** (HexedEffectExpiresProcedure), if alive and not UnholyBeam: particles f_123762_ ×25 and STYGIAN ×35 at y + 0.72, sound hexed (2.0, 1.0, PLAYERS). Then: **non-player in `#hexsafe`**: teleport to the nearest player in box 32 (no effect if none). **Other non-players**: **20 `magic` damage**. **Players** passing StygianSafetyCheck and not creative: 0.01 magic damage, then **health = health × 0.5**. **[quirk]** In 1.20.1, re-applying an active effect calls remove + add attribute modifiers, which fires this payload again. The source guards against that in blood and breath, but not in Explode or Souls. Port: fire only on natural expiry or removal, once. |
| `terramity:trembling` | NEUTRAL, hidden, no curative items | each tick randomly yaw ± 0.05 × min(remaining ticks, 40)° (camera shake that fades) |
| `terramity:tremor` | NEUTRAL, hidden | each tick yaw ± 0.2° and pitch ± 0.2° at random |
| `terramity:electric_shock_effect` | HARMFUL | see §4.3 |

Damage types (`data/terramity/damage_type`):

| id | exhaustion | scaling | effects |
|---|---|---|---|
| `energy` | 0.1 | never | none |
| `blood_boiling` | 0.1 | never | burning |
| `electric_shock` | 0.1 | never | poking |

Custom particle types (SimpleParticleType, alwaysShow true): `terramity:stygian_particle`, `terramity:soul_laser`, `terramity:electric_shock_particle`.

---

## 7. Sounds (`assets/terramity/sounds.json`; event id → file)
| event | file | used by |
|---|---|---|
| `stone_slide` | stone_slide | windup and end of every Guardian attack; effigy slam |
| `trail_guardian_laser` (sic) | trial_guardian_laser | laser start (2.0, 0.9) |
| `trial_guardian_alarm` | explode_alarm | explode t+15 |
| `trial_guardian_scream` | trial_guardian_scream | breath t+20; phase t+52 |
| `trial_guardian_knuckles` | pop_knuckles | phase t+14 and t+34 |
| `clap` | clap | clap t+30 |
| `ascendedbottom` (subtitle) | ascendedbottom | summon t+28; Guardian death; despawn; hand spawn; effigy/sentry death |
| `unlock` | unlock | padlock (1.5, 0.9); keyhole (1.5, 1.0) |
| `hexed` (subtitle) | hexed | Guardian arrival (3.0, 0.9); blood teleport; Hexed expiry |
| `buzz` (subtitle) | buzz | charged spikes, 0.33% per tick |
| `electric_shock` | electric_shock | Electric Shock zaps |
| `laser` | laser | sentry shot |
| `turret_start` | turret_start | sentry acquires a player |
| `ting` (subtitle) | ting | sentry hurt and death |
| `tg_hand_laser` | tg_hand_laser | Grimoire hand spawn |
| `tomeuse` (subtitle) | tomeuse | Grimoire use |
| `transmute` (subtitle) | transmute | Perish Staff |

Vanilla sounds used: `entity.iron_golem.hurt/death/step`, `entity.enderman.teleport`, `block.anvil.land`, `block.glass.break`, `block.soul_soil.break`, `particle.soul_escape`.

There is **no boss music**.

Lang names: "Trial Guardian", "Trial Guardian's Hand", "Dungeon Effigy", "Dungeon Sentry", "Stygian Soul", "Guardian's Padlock", "Spire Keyhole", "Spire Key", "Spikes", "Battery", "Stygian Bud", "Soul Lamp", "Omen Lamp", "Accursed Lamp", "Perish Staff", "Guardian Grimoire".

---

## 8. Procedure classes and what each does
| class | role |
|---|---|
| TrialGuardianOnEntityTickUpdateProcedure | Guardian per-tick: attack clock and chooser, phase trigger, laser spin, breath tick, facing |
| TrialGuardianAttackLaserProcedure | laser timeline (§2) |
| TGlaserForwardProcedure | 144 beam samples per tick, d −47.5…24 |
| TGLaserTwoProcedure | one beam sample: clip, box 0.2, 30 energy damage, soul_laser particle |
| TrialGuardianAttackExplodeProcedure | explode timeline |
| TrialGuardianAttackTeleportProcedure | rise, teleport, drop, slam timeline |
| SetPosTrialGuardianProcedure | teleport to the nearest non-Guardian entity in box 32, at y + 6 |
| ThreeByThreeBreakProcedure | block-crack particles only (levelEvent 2001), with a coordinate typo |
| TrialGuardianAttackSummonProcedure | effigy summon timeline |
| TGEffigySummonProcedure | one effigy at the 2-block view clip ± 1 offset, plus particles |
| TrialGuardianAttackBreathProcedure | breath timeline and Trembling burst |
| TGBreathProcedure | per-tick breath particles and 6 hit spheres |
| TrialGuardianAttackClapProcedure | soul summon timeline |
| TGPhaseTransitionProcedure | phase 2 sequence, lamp swap, texture swap |
| TGPhaseTwoConditionProcedure / TGPhaseTwoConditionFlippedProcedure | goal gates (phase 2 / phase 1) |
| IsNotSpinningConditionProcedure | target goal gate (!DATA_laser) |
| DuskrokCanAttackConditionProcedure | HurtByTarget gate (no entity_attacking); shared with Duskrok |
| TrialScalingProcedure | config health and full heal at spawn |
| MultiplayerBossScalingProcedure | ×(1 + 0.667·n) when n > 1 players in box 32 |
| TrialGuardianDeathTimeIsReachedProcedure | death FX, omen→soul lamps r 49 |
| TrialGuardianDespawnProcedure (LivingDeathEvent) | remove the Guardian 20 ticks after a nearby player dies (config) |
| TrialGuardianDespawnTwoProcedure | despawn FX, omen→soul lamps r 49 |
| TrialGuardianBuffProcedure | Music Sheet of the Trial Guardian buff (cut): Weakness and Resistance for 600 ticks, by song id |
| GuardiansPadlockOnBlockRightClickedProcedure | key check, consume, titles, spawn at t+25 |
| SpireKeyholeOnBlockRightClickedProcedure | key check, consume, KeyholeBreak at t+15 |
| KeyholeBreakProcedure | remove all keyholes in −4…+3 cube |
| SpikesUpdateTickProcedure / SpikesNeighbourBlockChangesProcedure / SpikesEntityWalksOnTheBlockProcedure | spikes charge state, FX and damage |
| ElectricShockEffect* procedures | zap loop, particles, tremor |
| StygianBloodUpdateTickProcedure / StygianBloodMobplayerCollidesBlockProcedure / StygianSafetyCheckProcedure | blood FX, Hexed and damage, hexsafe teleport, item curse and transmute, immunity check |
| StygianBudBlockValidPlacementConditionProcedure | needs a solid block below |
| HexedEffectExpiresProcedure | Hexed payload (§6) |
| TremblingOnEffectActiveTickProcedure / TremorOnEffectActiveTickProcedure | camera jitter |
| EntityAttackingEffectStartedappliedProcedure / EntityAttackingEffectExpiresProcedure | ∓30 movement speed |
| DungeonEffigyOnEntityTickUpdateProcedure / DungeonEffigySlamProcedure | effigy facing, clock and slam |
| SoulshotProjectileProjectileHitsLivingEntityProcedure / SoulshotProjectileWhileProjectileFlyingTickProcedure | soulshot splash and trail |
| DuskrokDeathTimeIsReachedProcedure | effigy and sentry death FX (shared) |
| DungeonSentryOnEntityTickUpdateProcedure | sentry turret clock and shots |
| LaserProjectileWhileProjectileFlyingTickProcedure / BulletHitsEntityProcedure | soul laser no-gravity, 120-tick life, i-frame reset |
| StygianSoulEntityTickProcedure / StygianSoulOnInitialEntitySpawnProcedure / StygianSoulPlayerCollidesWithThisEntityProcedure / StygianSoulParticlesProcedure / StygianSoulDeathTimeIsReachedProcedure | soul homing, lifetime, touch damage, FX |
| TGHandOnEntityTickUpdateProcedure / TGHandOnInitialEntitySpawnProcedure | hand spin, laser, lifetime, FX |
| GuardianGrimoireRightclickedProcedure | (cut item) casts a TG Hand |
| PerishStaffRightclickedProcedure | bedrock → decayed bedrock |
| EntityAnimationFactory (LivingTickEvent) | copies the synced ANIMATION string into the client animation field |

---

## 9. Content tied to this feature that belongs to cut categories
- **Weapons and gear:** perish_staff (tool), guardian_grimoire (weapon; the TG Hand's only source), giant_dungeon_slab (shield), guardians_hand (curio, +1 reach), chthonic_cursemark (curio, ×1.5 damage dealt, ×2 damage taken), energized_core (curio, −50% explosion damage, active explosion).
- **Smithing templates (armour upgrades):** hellspec_upgrade_smithing_template, conductite_upgrade_smithing_template, void_upgrade_smithing_template.
- **Music sheets:** music_sheet_of_the_trial_guardian (Guardian drop), music_sheet_of_null (chest).
- **Accessories in chest pool 4:** ring_of_rejuvenation_plus, rush_ring_plus, leap_ring_plus, tearstone_ring, warp_whistle, gravity_gauntlet, divergency_gauntlet, shinobi_sash, sarashi, stillness_scarf, prismatic_scarf, null_scarf, anxiety_amulet, ancient_stone_mask, power_bracelets, hurricane_belt, anvil_talisman, scuba_gear, flippers.
- **Consumables:** celestial_brew, acidic_ampoule, extremely_thick_oil.
- **Ores, metals and gems:** dimlite_nugget, iridium_chunk, iridescent_shard, ruby, sapphire, topaz, onyx, daemonium, daemonium_chunk; bedrock_black_matter_ore / decayed_black_matter_ore; black_matter. The gem blocks in the template (ruby, sapphire, topaz, onyx, daemonium) need a structure processor swap.
- **Other Terramity materials referenced (keep-or-substitute decision):** lost_soul and spiteful_soul (mob drops; also the soul/omen lamp recipes), fairy_dust, electronic_scrap (battery recipe), dimlite_round_projectile (sprite of both arrow projectiles), decayed_bedrock / decayed_bedrock_dust.
- **Enchantment:** QuickerCooling (scales the Perish Staff cooldown).
- **Curio:** stygian_safety_talisman (StygianSafetyCheck).
- **Effect:** `terramity:immunity`.

## 10. Port notes (summary of the [quirk]s)
1. Pre-attack `lookAt` uses look-vector y as world Y (Guardian and Effigy). Aim level or at the target instead.
2. Teleport picks the nearest *any* entity. Restrict it to players.
3. ThreeByThreeBreak spawns particles only, and has a coordinate typo.
4. Breath reach (about 3 blocks) is smaller than the model suggests.
5. At ≤ 15 HP the Guardian stops all specials.
6. The padlock allows unlimited stacked Guardians.
7. Hexed's half-health payload can double-fire on re-application (1.20.1 behaviour). Gate it.
8. The `entity_attacking` speed hack edits the base value. Use a modifier.
9. Stygian Souls can home on non-players.
10. The phase-2 emissive texture `trial_guardian_2_e.png` is unused.
11. Perish Staff loses durability on every use.
12. The chest table lives under `loot_tables/blocks/`.
13. Explode uses TNT interaction and ignores the MobGriefing config; only crumbled bricks and soft blocks are at risk.
14. Particle and damage-type SRG ids marked *(inferred)* should be confirmed against a 1.20.1 SRG table if exact parity matters.
