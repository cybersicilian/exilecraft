# Terramity 0.9.8 — Super Sniffer and Ultra Sniffer: behaviour spec

Source: decompiled Terramity 0.9.8 (Forge 1.20.1, MCreator, GeckoLib 4). This spec is for a clean-room rebuild
on NeoForge 1.21.1 + GeckoLib 4. All numbers are copied from the code. "tN" means N server ticks after the
procedure started (`TerramityMod.queueServerWork(N, …)`, a server-tick delay queue). Positions written as `x,y,z`
are the boss position **captured when the procedure started**, unless the text says "current position".
"Cube ±r around P" means `new AABB(P,P).inflate(r)`: an axis-aligned cube of half-size r, not a sphere.

## 0. Conventions and SRG names resolved

| SRG / call | Meaning used below | Confidence |
|---|---|---|
| `Attributes.f_22276_/77/78/79/81/82/84` | MAX_HEALTH / FOLLOW_RANGE / KNOCKBACK_RESISTANCE / MOVEMENT_SPEED / ATTACK_DAMAGE / ATTACK_KNOCKBACK / ARMOR | sure |
| `DamageTypes.f_268631_` | IN_FIRE | high (MCreator immunity-list order) |
| `DamageTypes.f_268671_` | FALL | high |
| `DamageTypes.f_268450_` | LIGHTNING_BOLT | high |
| `DamageTypes.f_268565_` | EXPLOSION | high |
| `DamageTypes.f_268566_` | GENERIC (MCreator's default "damage" type; used for beams, dashes, strikes) | medium — verify |
| `DamageTypes.f_268464_` | probably PLAYER_ATTACK (only used by the cut Ultra Sniffer's Pelt) | low |
| `MobEffects.f_19606_ / f_19601_ / f_19609_ / f_19610_ / f_19597_ / f_19605_` | RESISTANCE / INSTANT_HEALTH / INVISIBILITY / BLINDNESS / SLOWNESS / REGENERATION | sure |
| `ParticleTypes.f_123813_` | probably EXPLOSION (uppercut blast) | low — verify |
| `ParticleTypes.f_123763_` | a white puff (dash puff, death puff); probably POOF or CLOUD | low — verify |
| `ParticleTypes.f_123764_` | unresolved (Giant Sniffer's Hoof hit particle; item is cut) | — |
| `RenderType.m_110473_` / `m_110488_` | entityTranslucent / eyes (emissive glow layer) | high |
| `ParticleRenderType.f_107431_` / `f_107432_` | PARTICLE_SHEET_TRANSLUCENT / PARTICLE_SHEET_LIT | high |
| `EntityType.f_271264_` / `f_20465_` | minecraft:sniffer / minecraft:lightning_bolt | sure |
| `LightningBolt.m_20874_(true)` | setVisualOnly(true): no fire, no damage, **no thunderHit / EntityStruckByLightningEvent** | sure |
| `Entity.m_20331_ / m_20225_ / m_20242_ / m_6842_` | setInvulnerable / setSilent / setNoGravity / setInvisible | sure |
| `Entity.m_7618_(EYES, pos)` | lookAt (sets yRot/xRot instantly) | sure |
| `Entity.m_20205_()` | getBbWidth | sure |

Effect constructor shorthand: `Effect(dur, amp, ambient, visible)`. Duration `-1` = infinite.

Infinite-duration INSTANT_HEALTH quirk (used deliberately at phase changes): in 1.20.1 an infinite effect
ticks with `isDurationEffectTick(entity.tickCount, amp)`, which for instant effects is `tickCount >= 1` →
true every tick, so `INSTANT_HEALTH amp 4, -1` heals `4 << 4 = 64 HP` **every tick** until removed. That is how
the bosses refill to full health in phase 2. Re-implement as "heal to max over the window" (or heal 64/tick).

Terramity common config (`TerramityCommonConfig.toml`) values that gate this content:
`Super Sniffer Health` = 550.0, `Ultra Sniffer Health` = 900.0, `Multiplayer Boss Health Scaling` = true,
`Can Bosses Despawn` = true, `MobGriefing` = true (Terramity's own flag, **not** the vanilla gamerule).

---

## 1. Summoning chain

1. **Super Sniffer** — `SuperSnifferSpawnProcProcedure` (`@SubscribeEvent EntityStruckByLightningEvent`).
   When any `minecraft:sniffer` (vanilla `Sniffer`) is struck by a real (non-visual) lightning bolt:
   - the sniffer is discarded (`discard()`, no drops);
   - `terramity:super_sniffer` is spawned at `BlockPos(x,y,z)` of the sniffer with reason MOB_SUMMONED
     (`EntityType.spawn` → runs finalizeSpawn), yaw = random 0–360;
   - every Player in a cube ±32 receives `/title @s title "§2§l§oSuper Sniffer"` and
     `/title @s subtitle "§7§lA monster unchained..."` (dark green bold italic / grey bold);
   - sound `terramity:super_sniffer_extreme_sniff`, NEUTRAL, vol 3.0, pitch 1.0.
   - The event is not cancelled. Sources of lightning in practice: thunderstorms, Channeling trident.
   - Related data: Terramity adds a shaped recipe for `minecraft:sniffer_egg`
     (`moss_block ×3 / iridescent_shard, egg, iridescent_shard / daemonium ×3`, file
     `data/terramity/recipes/sniffer_egg_recipe.json`) — the intended way to get a sniffer.
2. **Ultra Sniffer** — `SuperSnifferItIsStruckByLightningProcedure` (called from SuperSnifferEntity
   `thunderHit` override). If the Super Sniffer is in **phase 2** and `health <= maxHealth * 0.1`:
   - spawn `terramity:ultra_sniffer` at `BlockPos(x, y+5, z)` (MOB_SUMMONED → finalizeSpawn), copying the Super's
     yRot (to yRot, body rot, head rot) and xRot;
   - particles: 100 `terramity:holy_glint` at y+2 (spread 1,1,1, speed 0.35) and 100 `terramity:blue_energy_smoke`
     at y+8 (spread 1,2,1, speed 0.5);
   - the Super Sniffer is discarded (no loot, no XP, no vanilla-sniffer respawn).
   - The Super Sniffer is immune to lightning *damage* but `thunderHit` still fires. Its own ambient lightning is
     visual-only and never triggers this, so the player must bring lightning (Channeling trident in a storm).
   - If instead the Super Sniffer is simply killed in phase 2, it dies normally and drops its loot. The Ultra
     Sniffer is an optional super-boss.

---

## 2. Super Sniffer (`terramity:super_sniffer`)

### 2.1 Type, size, attributes
- Class `SuperSnifferEntity extends Monster implements GeoEntity`; MobCategory MONSTER; `fireImmune()`;
  tracking range 96, update interval 3, receives velocity updates.
- Base EntityType size **1.8 × 5.0**, then `getDimensions()` scales by **1.3** → effective hitbox **2.34 × 6.5**
  (`refreshDimensions()` every tick). Eye height fixed at **4.7** (not scaled).
- Renderer scales the model by **1.4**; shadow radius 1.0; no death rotation (`getDeathMaxRotation = 0`).
- Attributes: movement speed **0.275**, max health **550** (then overridden from config, see 2.2), armor **4**,
  attack damage **30**, follow range **96**, knockback resistance **6.0** (vanilla clamps to 1.0),
  attack knockback **3.0**.
- XP reward **300**. Step height 1.0. `setPersistenceRequired()`, `removeWhenFarAway → false`,
  `canChangeDimensions → false`, `noCulling = true`. MobType UNDEFINED.
- Move control: custom `SlowRotMoveControl` — body yaw turns toward the move target at
  `5 + additionalRot*5` degrees/tick, `additionalRot` ramps +0.1/tick up to 1.0 while moving and decays −0.03/tick
  when idle (i.e. 5→10°/tick, far slower than vanilla's 90°). Otherwise vanilla MoveControl logic (jump when blocked).
  Note: every tick the boss also calls `lookAt(EYES, target feet)` (see 2.5), so its *facing* (yRot/xRot) snaps to the
  target; only walking turns are slow.

### 2.2 Spawn / health scaling (`SniffScalingProcedure`, from finalizeSpawn)
- Base MAX_HEALTH := config `Super Sniffer Health` (550.0); health := max.
- `MultiplayerBossScalingProcedure` (if config `Multiplayer Boss Health Scaling`): count non-spectator Players in a
  cube ±32. `scale = 1 + 0.667 × count`. If `count > 1`, base MAX_HEALTH *= scale. Health := max.
  (So 1 player = ×1, 2 = ×2.334, 3 = ×3.001, 4 = ×3.668.)
- `SuperSnifferOnInitialEntitySpawnProcedure` (sets persistent bools phaseTwo/transform/spiritBomb) exists but is
  **never called** — dead code.

### 2.3 Synced data (all saved to NBT as `Data<name>`, texture as `Texture`)
`DATA_timer` int 0, `DATA_phase_two` bool false, `DATA_dashing` false, `DATA_beam` false, `DATA_spirit_bomb` false,
`TEXTURE` string `"super_sniffer_base"`, `ANIMATION` string (MCreator animation sync; `"undefined"` = none).

### 2.4 Goals (priority order)
Target selector:
1. `NearestAttackableTargetGoal<Player>(mustSee=false, mustReach=false)`.
4. `HurtByTargetGoal()`.

Goal selector:
2. `MeleeAttackGoal(speed 1.5, followEvenIfNotSeen=true)`, reach² **10.24** (3.2 blocks), runs only while
   **PhaseTwoCondition**: no `terramity:entity_attacking` effect AND `phase_two`.
3. `MeleeAttackGoal(speed 1.1, true)`, reach² **10.24**, runs only while **PhaseOneCondition**:
   `beam == true` → true; else false if it has `entity_attacking` or `phase_two`; else true.
   (So while a beam/spirit-bomb move is running — in either phase — this goal is active, which keeps the boss facing
   and swinging at a target that comes within 3.2 blocks even though its speed is frozen.)
5. `FloatGoal`.
- Port note: 1.20.1 MeleeAttackGoal compares `distanceToSqr(target) <= getAttackReachSqr()`; 1.21.1 uses
  `isWithinMeleeAttackRange` (bounding-box based). Override it to reproduce "centre distance ≤ 3.2". Vanilla
  attack cooldown 20 ticks.
- Melee hit: vanilla `doHurtTarget` with attack damage 30 and attack knockback 3.

### 2.5 Per-tick logic (`SuperSnifferOnEntityTickUpdateProcedure`, server+client baseTick)
If the boss has a LivingEntity target:
- **Move scheduler** runs only if it does **not** have `entity_attacking` and `health > 10`:
  - **Spirit Bomb check** (first): if no RESISTANCE, `spirit_bomb == false`, `phase_two`, and
    `health < maxHealth × 0.33` → `setAnimation("spirit_bomb")` + Spirit Bomb move (2.6.8).
  - Then: if `timer >= threshold` (threshold **40** in phase 1, **20** in phase 2 — `SuperSnifferReturnPhaseTwoTimerProcedure`)
    roll `moveChance = randInt[1..7]` (inclusive) and try the move whose range condition holds (distance = centre
    `distanceTo(target)`):
    | roll | move | condition | animation |
    |---|---|---|---|
    | 1 | Stomp | dist ≤ 8 | `stomp` |
    | 2 | Slam | dist ≤ 10 | `slam` |
    | 3 | Dash | dist ≥ 7 | `dash` |
    | 4 | Uppercut | dist ≤ 10 | `uppercut` |
    | 5 | Teleport | dist ≥ 7 | `teleport` |
    | 6 | Kamehameha | dist ≥ 6 | `kamehameha` |
    | 7 | Teleport Slam | phase 2 only (no range check) | `teleport_slam` |
    If the condition fails nothing happens and the timer stays ≥ threshold, so it re-rolls next tick (effectively a
    uniform pick among currently-valid moves, one roll per tick).
  - Else `timer += 1`.
- **Dash contact damage**: if `dashing` and `tickCount % 2 == 0`: every LivingEntity ≠ self in a cube ±2.5 around
  the boss takes **36** damage (GENERIC, attacker = boss). Invulnerability frames are **not** reset (normal 10-tick
  i-frames apply).
- If the boss does **not** have RESISTANCE: `lookAt(EYES, target.x, target.y, target.z)` every tick (aims at the
  target's feet).

Independently of target, while `phase_two` and `health > 0`:
- every 16 ticks: sound `terramity:super_sniffer_aura` NEUTRAL 2.0/1.0 at boss; re-assert texture `super_sniffer_super`;
- every 90 ticks: one **visual-only** lightning bolt at `(x ± rand[0,96), y, z ± rand[0,96))`;
- every tick: 2 `terramity:holy_glint` particles at y+4 (spread 1.0, 0.3, 1.0; speed rand 0.075–0.15).

### 2.6 Moves
Every move starts by setting `timer = 0` and applying `terramity:entity_attacking` for a fixed time
(amplifier 10000, not ambient, invisible). **`entity_attacking`** (`EntityAttackingMobEffect`, hidden from GUI):
on apply, base MOVEMENT_SPEED −30; on expire, +30 (i.e. the boss cannot walk while it lasts). Port as a plain
"attacking" state that zeroes movement — do not do base-value arithmetic.
`(t>0 guard)` below means the step only runs if `health > 0`.

#### 2.6.1 Stomp (`SuperSnifferStompProcedure`) — EA 33 ticks
- t0: velocity := 0; noGravity := true.
- t13: sound `super_sniffer_extreme_sniff` HOSTILE 2.0/1.3.
- t26 (guard): **StompEffect** at the block 1 block ahead of the boss's eyes (x,z of the clip-result block of
  `eye → eye + look×1.0`, OUTLINE, no fluids), y = captured y:
  - Players in cube ±24 of that point: `terramity:trembling` 30 ticks (camera shake, §6).
  - Sound `terramity:massive_thud` HOSTILE 3.0/0.8.
  - **Shockwave** `SuperSnifferWaveEffect.createShockwave(center=(int x, int y−1, int z), maxRadius 6, damage 35)` (§2.8).
  - (Two `execute command ""` calls with empty strings — no-ops, ignore.)
- t40: `timer := 10`; noGravity := false.

#### 2.6.2 Slam (`SuperSnifferSlamProcedure`) — EA 70 ticks
- t0: noGravity := true; velocity := 0.
- t5: sound `minecraft:entity.sniffer.happy` HOSTILE 2.0/0.8.
- t44 (guard): **SlamEffect** at the block 1 ahead of the eyes (as stomp): players ±24 trembling 30; sound
  `massive_thud` HOSTILE 3.0/0.8; shockwave radius **10**, damage **35**.
- t53 (guard): every LivingEntity ≠ boss in cube ±3.5 around the captured start position takes **30** (EXPLOSION,
  attacker = boss); sound `minecraft:entity.generic.explode` NEUTRAL 3.0/0.9; 50 `terramity:bomb_smoke`
  (y + rand(−3,3), spread 2,0,2, speed 0.5–0.7) and 50 `terramity:bomb_smoke_dark` (same, speed 0.15–0.25);
  players ±24 get trembling 50.
- t80: `timer := 0`; noGravity := false.

#### 2.6.3 Dash (`SuperSnifferDashProcedure`) — EA 60 ticks
- t0: sound `entity.sniffer.happy` NEUTRAL 6.0/1.0; noGravity := true.
- t30 (guard): if target: `dashing := true`, lookAt target. Sounds `terramity:poof` NEUTRAL 2.0/1.2 and
  `entity.sniffer.searching` NEUTRAL 4.0/1.0; 100 puff particles (`f_123763_`) at y+1 (spread 1, speed 0.15–0.3);
  velocity := `(look.x × 2, 0.1, look.z × 2)` (with air friction 0.91 this carries ≈20 blocks).
- t53 (guard): `dashing := false`; noGravity := false.
- t70: `timer := 30`.
- Damage comes from the dash contact check in 2.5 (36 per 2 ticks while `dashing`).

#### 2.6.4 Uppercut (`SuperSnifferUppercutProcedure`) — EA 28 ticks
- t0: lookAt target; sound `entity.sniffer.happy` NEUTRAL 6.0/1.0.
- t9 (guard): 20 puff particles at y+1; lunge velocity := `(look.x × 1.7, 0.1, look.z × 1.7)`.
- t12 (guard): sound `entity.generic.explode` NEUTRAL 6.0/1.0 at current pos; 12 `f_123813_` (explosion?) particles at
  y+0.25 (spread 2,0.3,2, speed 0.1). Every **Entity** (any type — items/arrows included) ≠ boss in cube ±2.5 of the
  current position: sound `terramity:super_sniffer_kill` NEUTRAL 6.0/1.0, **25** damage (EXPLOSION, no attacker),
  velocity.y := **2.0** (launch, keeps horizontal velocity).
- t33: `timer := 0`.

#### 2.6.5 Teleport (`SuperSnifferTeleportProcedure`) — EA 42 ticks
- t0: sound `entity.sniffer.searching` HOSTILE 2.0/1.2.
- t24 (guard): sound `terramity:super_sniffer_warp` HOSTILE 2.0/1.0 (at start pos); **TeleportMath** (§2.9).
- t40: `timer := 35`.

#### 2.6.6 Teleport Slam (`SuperSnifferTeleportSlamProcedure`, phase 2 only) — EA 96 ticks
- t0: noGravity := true; sound `entity.sniffer.searching` HOSTILE 2.0/1.2.
- t24 (guard): sound `super_sniffer_warp` HOSTILE 2.0/1.0 at current pos; if target: teleport to
  `(target.x, target.y + 14, target.z)`.
- t55: noGravity := false; `dashing := true` (contact damage 36/2 ticks while falling and after landing).
- t75 (guard): if the block 1 or 2 below the current position is non-air → SlamEffect at the **current** position
  (trembling 30, thud, shockwave radius 10, damage 35).
- t87: `dashing := false`; (guard) sound `super_sniffer_warp` + TeleportMath.
- t100: `timer := 35`.

#### 2.6.7 Kamehameha (`SuperSnifferKamehamehaProcedure`) — EA 190 ticks
- t0: `beam := true`; lookAt target; sound `super_sniffer_extreme_sniff` NEUTRAL 6.0/1.0.
- t30 (guard): sound `terramity:super_sniffer_beam_charge` NEUTRAL 6.0/1.0.
- t70 (guard): sound `terramity:super_sniffer_beam_fire` NEUTRAL 6.0/1.0; create `terramity:sniffer_kamehameha` at
  `BlockPos(x, y+3, z)` (MOB_SUMMONED, finalizeSpawn runs), random yaw, persistent `owner` = boss UUID string,
  `maxLifeTime` = **22.0**, `shouldSynchroRot := true`; add to world. Beam behaviour in §4.
- t195: `beam := false`; `timer := 0`.
- Effective beam duration: 20 damage pulses × 3 ticks = 60 ticks (≈t73–t133), despawn ≈t145.

#### 2.6.8 Spirit Bomb (`SuperSnifferSpiritBombProcedure`, phase 2, HP < 33 %, **once per fight**) — EA 240 ticks
Trigger and animation `spirit_bomb` come from the tick logic. `spirit_bomb` is set true and **never reset**.
- t0: `beam := true`, `spirit_bomb := true`; lookAt target; sound `terramity:super_sniffer_random` NEUTRAL 6.0/1.0.
- t25: noGravity := true; sound `super_sniffer_warp` HOSTILE 2.0/1.0; teleport to
  `(cur.x + rand(−10,10), cur.y + 11, cur.z + rand(−10,10))` (hovering).
- t40: create `terramity:spirit_bomb` at `BlockPos(cur.x, cur.y + 28, cur.z)`, random yaw, persistent `owner` = UUID.
  Spirit bomb behaviour in §5.
- t228: noGravity := false; sound `super_sniffer_warp`; TeleportMath (back next to target).
- t245: `beam := false`; `timer := 0`.

### 2.7 Phase change 1 → 2 (`SnifferDeathProcProcedure`, `@SubscribeEvent LivingDeathEvent`)
If a Super Sniffer would die while `phase_two == false`:
- cancel the death; health := 1; RESISTANCE amp 255 infinite (ambient, invisible) — full immunity;
  `entity_attacking` amp 0 infinite; `setAnimation("transformation")` (10.58 s ≈ 211 ticks).
- schedule `randInt[12..15]` visual-only lightning bolts, each at a random delay `randInt[40..150]`, at
  `(x ± rand[0,96), y, z ± rand[0,96))`.
- t40: Players in cube ±18: `terramity:tremor` 142 ticks (light camera shake, §6).
- t76: sound `super_sniffer_random` NEUTRAL 4.0/1.0; 15 `holy_glint` at boss y+3.3 (spread 0.3,0.3,0.1, speed 0.3–0.4).
- t108: 15 `holy_glint` again.
- t162: INSTANT_HEALTH amp 4 infinite (→ full heal, see §0); Players ±18: trembling 30; `phase_two := true`;
  texture `super_sniffer_super`; sound `terramity:super_sniffer_phase_transition` NEUTRAL 4.0/1.0; 25 `holy_glint`.
- t192: sound `super_sniffer_warp` HOSTILE 2.0/1.0; TeleportMath.
- t210: remove INSTANT_HEALTH, RESISTANCE, `entity_attacking`. Phase 2 fight begins (faster timer threshold 20,
  melee goal speed 1.5, Teleport Slam unlocked, Spirit Bomb at < 33 %, ambient aura/lightning/glints).

### 2.8 Shockwave (`SuperSnifferWaveEffect.createShockwave(level, center, maxRadius, damage)`)
For `radius = 2 … maxRadius`: the ring = all `(dx,0,dz)` offsets with `radius−0.5 ≤ sqrt(dx²+dz²) ≤ radius+0.5`.
Each ring fires after **radius × 2** ticks (Ultra variant: radius × 1). For each ring block `pos`:
- particle command `particle sweep_attack ~ ~ ~ 0 0 0 1 0 normal` at `(pos + 0.5, pos.y + 1.1, pos + 0.5)`;
- if config MobGriefing and the block is not air and not water and not empty: summon a `falling_block` of the
  same block at `pos.y + 0.5` (Ultra: +0.2) with `Time:1`, `Motion:[0,0.2,0]`, then set the block to air
  ("terrain heave": the block hops up and lands back). **Bedrock and block entities are not excluded** — the port
  should skip unbreakable blocks (destroySpeed < 0), block entities and fluids, and ideally re-place the block
  instead of using falling blocks;
- every LivingEntity intersecting `new AABB(pos).inflate(0.5)` (the ring block's cell grown by 0.5 on every side,
  i.e. x/z ∈ [pos−0.5, pos+1.5], y ∈ [pos.y−0.5, pos.y+1.5] — catches anything standing on that block), except
  Super Sniffers (Ultra variant: except Ultra Sniffers), takes `damage` (Super: **FALL** damage type, no attacker —
  so Feather Falling reduces it; Ultra: GENERIC) and gets velocity.y := 0.8 (knock-up).
Net: an expanding ring of hopping blocks that hits whatever stands on the ring as it passes; jumping over the ring
dodges it. The centre is `(int)x, (int)y − 1, (int)z` (the floor under the boss's 1-block-ahead point).

### 2.9 TeleportMath (`TeleportMathProcedure`, shared)
If target: candidate = `(target.x ± 1.5, target.y, target.z ± 1.5)` (each sign independently 50/50,
`MerlinTeleportRNGProcedure`). Re-roll up to 250 times while (block below is not a solid/occluding block) OR
(block at feet is solid) OR (block at feet is `terramity:stygian_blood`). Teleport to the last candidate
(even if the failsafe ran out). Then INVISIBILITY 6 ticks (ambient, invisible particles).

### 2.10 Immunities
`hurt` returns false for IN_FIRE, FALL and LIGHTNING_BOLT damage types. Entity type is fireImmune (lava/on-fire).
Not immune to explosions, projectiles or anything else. RESISTANCE 255 during the phase change.

### 2.11 Boss bar
`ServerBossEvent(displayName, RED, NOTCHED_12)`; players added in `startSeenByPlayer`, removed in
`stopSeenByPlayer`; progress = health / maxHealth updated in `customServerAiStep`.

### 2.12 Sounds (vanilla entity sounds)
Ambient `minecraft:entity.sniffer.idle`; hurt `minecraft:entity.sniffer.hurt`; death `minecraft:entity.sniffer.death`;
step `minecraft:entity.iron_golem.step` at vol 0.15, pitch 1.0.

### 2.13 Death
- On `die()`: `SuperSnifferEntityDiesProcedure` → texture back to `super_sniffer_base`; sound
  `terramity:super_sniffer_death` NEUTRAL 5.0/1.0. Loot table drops now (§8).
- `tickDeath` override: deathTime counts to **99** (vanilla 20), then `remove(KILLED)`, drop XP, and
  `SuperSnifferDeathTimeIsReachedProcedure`: 100 puff particles (`f_123763_`, spread 1, speed 0.2), sound
  `minecraft:entity.generic.extinguish_fire` HOSTILE 2.0/1.0, and **spawn a vanilla `minecraft:sniffer`** at the
  position (the sniffer "returns to normal").
- Animation `death` (5 s) plays from the movement controller while dying.

### 2.14 On kill / player death
- `awardKillScore` → `SuperSnifferThisEntityKillsAnotherOneProcedure`: sound `super_sniffer_kill` NEUTRAL 6.0/1.0
  at the boss. If config `Can Bosses Despawn` and the victim is a Player: after 20 ticks, sound `super_sniffer_warp`
  NEUTRAL 6.0/1.0, 100 puff particles, and the boss is discarded (no loot).
- `SuperSnifferDespawnProcedure` (`LivingDeathEvent` of a Player, config `Can Bosses Despawn`): every Super or
  Ultra Sniffer in a cube ±32 of the dead player: after 20 ticks, if the player is still dead, sound
  `super_sniffer_warp` NEUTRAL 6.0/1.0 at the player's death spot and discard the boss.

---

## 3. Ultra Sniffer (`terramity:ultra_sniffer`)

Same class skeleton as the Super Sniffer (identical goals, conditions, sounds, immunities, controllers, tickDeath
at 99, kill/despawn hooks — the Ultra also calls `SuperSnifferThisEntityKillsAnotherOneProcedure`). Differences:

### 3.1 Type, size, attributes
- Base size 1.8 × 5.0 scaled **1.4** → hitbox **2.52 × 7.0**; eye height **4.5**; renderer model scale **1.5**.
- Movement speed **0.3**, max health **900** (config `Ultra Sniffer Health`), armor **60** (vanilla clamps ARMOR at
  30 — decide whether to keep the clamp), attack damage **85**, follow range 96, knockback resistance 6.0,
  attack knockback 3.0. XP **2560**.
- No `thunderHit` override (lightning does nothing special).
- Boss bar `WHITE, PROGRESS`.
- Synced data: `DATA_timer`, `DATA_phase_two`, `DATA_dashing`, `DATA_beam`, `DATA_can_teleport` (unused),
  `DATA_spawning` (default **true**), `DATA_galick_gun` (set, never read), `DATA_final_kamehameha`;
  texture default `"ultra_sniffer_blue"`.
- Goals: as 2.4 with `UltraSnifferPhaseOne/TwoCondition` (same logic on Ultra's data).

### 3.2 Spawn cinematic (`UltraSniffScalingProcedure`, from finalizeSpawn)
- INVISIBILITY 2 ticks; base MAX_HEALTH := config 900, health := max; multiplayer scaling (2.2).
- `setAnimation("spawn")` (11 s = 220 ticks); noGravity := true; **invulnerable := true**;
  `entity_attacking` 220 ticks amp 0.
- Players in cube ±24: `/title @s title "§b§l§oUltra Sniffer"` (aqua bold italic); `tremor` 161 ticks; after 161 ticks
  `trembling` 35 ticks.
- Sound `terramity:summon_ultra_sniffer` HOSTILE 5.0/1.0.
- `randInt[20..26]` visual-only lightning bolts at random delays `randInt[1..220]`, ±96 around.
- t160: noGravity := false; velocity := (0, −40, 0) (slams down from +5).
- t163: sound `massive_thud` HOSTILE 2.0/1.0; **Ultra StompEffect** at `(x, y−5, z)` (§3.5.1).
- t220: `spawning := false`; invulnerable := false.

### 3.3 Per-tick logic (`UltraSnifferOnEntityTickUpdateProcedure`)
With a target, no `entity_attacking`, health > 10:
- **Final Kamehameha check** first: no RESISTANCE, `final_kamehameha == false`, `phase_two`,
  `health < maxHealth × 0.33` → `setAnimation("final_kamehameha")` + Final Kamehameha (3.5.10). Once per fight.
- If `timer >= threshold` (40 phase 1 / 20 phase 2) roll `randInt[1..9]`:
  | roll | move | condition | animation |
  |---|---|---|---|
  | 1 | Stomp | dist ≤ 10 | `stomp` |
  | 2 | Slam | dist ≤ 10 | `slam` |
  | 3 | Teleport | dist ≥ 7 | `teleport` |
  | 4 | Uppercut | dist ≤ 10 | `uppercut` |
  | 5 | Teleport Slam | dist ≥ 5 | `teleport_slam` |
  | 6 | Galick Gun | dist ≥ 5 | `jump_kamehameha` |
  | 7 | Dash | dist ≥ 4 | `dash` |
  | 8 | Flip | phase 2 only | `flip` |
  | 9 | Counter | phase 2 only | `counter` |
  else `timer += 1`.
- Dash contact damage while `dashing`, every 2 ticks: LivingEntity ≠ self in cube ±2.5 takes **105** (GENERIC, attacker).
- lookAt target every tick unless RESISTANCE.

While health > 0 (any target state):
- phase 2: texture `ultra_sniffer_ultra`; if not `spawning`: 2 `terramity:shiny_glint` per tick at y+4
  (spread 1,0.3,1, speed 0.075–0.15).
- phase 1: every 16 ticks sound `super_sniffer_aura` NEUTRAL 2.0/1.0; if not `spawning`: 2 `terramity:ultra_glint`
  per tick at y+4.
- every 90 ticks (both phases): a visual-only lightning bolt ±96, at y−3.

### 3.4 Phase change 1 → 2 (`UltraSnifferDeathProcProcedure`, LivingDeathEvent)
If an Ultra Sniffer would die while `phase_two == false`:
- cancel death; health 1; RESISTANCE 255 infinite; `entity_attacking` amp 0 infinite; anim `transformation` (9 s).
- `randInt[25..30]` visual lightning bolts at delays `randInt[40..380]`, ±96.
- t34: `spawning := true`; Ultra StompEffect at the death position.
- t45: Players ±18: tremor 50; boss invisible, noGravity, teleport straight up **+30**.
- t95: visible; gravity on; INSTANT_HEALTH amp 4 infinite (full heal); texture `ultra_sniffer_ultra`; sound
  `terramity:ultra_sniffer_teleport` NEUTRAL 4.0/1.0; TeleportMath (next to target) then teleport **+30** up again.
- t103: velocity (0, −40, 0) (meteor drop next to the target).
- t105: `phase_two := true`; Players ±18 trembling 30; sound `massive_thud` NEUTRAL 4.0/1.0; `spawning := false`;
  Ultra StompEffect at the **original death position** (not the landing spot).
- t180: remove INSTANT_HEALTH, RESISTANCE, `entity_attacking`.

### 3.5 Ultra moves
#### 3.5.1 Stomp — EA 33
Identical to Super stomp except sniff pitch **1.4**; **Ultra StompEffect**: players ±24 trembling **35**; sound
`massive_thud` HOSTILE 3.0/**1.0**; `UltraSnifferWaveEffect` radius **9**, damage **125** (1 tick per ring,
GENERIC, falling blocks at +0.2). t40 `timer := 10`.

#### 3.5.2 Slam — EA 51
- t0 noGravity, velocity 0. t3 sound `entity.sniffer.happy` HOSTILE 2.0/0.6.
- t25 (guard) **Ultra SlamEffect** 1 block ahead of the eyes: trembling 35 (±24), `massive_thud` HOSTILE 3.0/1.2,
  Ultra wave radius **13**, damage **130**.
- t33 (guard): LivingEntity ≠ boss in cube ±**4.0** of start position: **100** EXPLOSION (attacker). 120 particles at
  y+rand(−3,3) (spread 2.3,0,2.3, speed 0.5–0.7): `bomb_smoke` in phase 2, `blue_energy_smoke` in phase 1. Sound
  `entity.generic.explode` NEUTRAL 3.0/0.9; players ±24 trembling 50.
- t57: `timer := 0`; gravity on.

#### 3.5.3 Teleport — EA 32
t0 `entity.sniffer.searching` HOSTILE 2.0/1.0; t9 (guard) `super_sniffer_warp` + TeleportMath; t32 `timer := 35`.

#### 3.5.4 Uppercut — EA 28
As Super, but sniff pitch 0.8; blast particles are 12 `bomb_smoke` (phase 2) / `blue_energy_smoke` (phase 1);
only **LivingEntity** targets; damage **130** EXPLOSION (no attacker); launch velocity.y 2.0. t33 `timer := 0`.

#### 3.5.5 Teleport Slam — EA 70
- t0 noGravity; sound `super_sniffer_random` HOSTILE 2.0/1.2.
- t10 (guard): `super_sniffer_warp` HOSTILE 2.0/1.0; INVISIBILITY 30; teleport to target + **12** Y.
- t43: gravity on; `dashing := true`; velocity (0, −40, 0) (instant drop).
- t44 (guard): if non-air within 2 blocks below → Ultra SlamEffect at current position (r 13, 130).
- t76: `timer := 35`. t87: `dashing := false` (so 105-per-2-ticks contact damage persists ~43 ticks after landing,
  including after EA ends at t70 — a lingering damage aura; consider keeping it, it reads as "electrified landing").

#### 3.5.6 Galick Gun (`UltraSnifferGalickGunProcedure`, anim `jump_kamehameha`) — EA 178
- t0: `beam := true`, noGravity, `galick_gun := true`; sound `super_sniffer_extreme_sniff` NEUTRAL 6.0/1.0.
- t16 (guard): velocity (0, 0.05, 0) (slow rise, ≈2.5 blocks total with drag); t146 velocity 0.
- t35 (guard): `super_sniffer_beam_charge` NEUTRAL 6.0/1.0.
- t80 (guard): `super_sniffer_beam_fire` NEUTRAL 6.0/1.0; create `terramity:galick_gun` at `BlockPos(cur.x, cur.y+3, cur.z)`,
  owner = UUID, `maxLifeTime` **15.0**, `shouldSynchroRot`. (13 pulses ≈ 39 ticks.)
- t145: gravity on, `dashing := true`, velocity (0, −40, 0).
- t147 (guard): if ground within 2 below → Ultra SlamEffect (r 13, 130).
- t175: `beam`, `galick_gun`, `dashing` := false; `timer := 0`.

#### 3.5.7 Dash — EA 77
- t0: `entity.sniffer.happy` NEUTRAL 6.0/1.0; noGravity.
- t29 (guard): invisible; if target: teleport to `(cur.x, target.y + 3, cur.z)`.
- t31 (guard): if target: sound `ultra_sniffer_teleport` HOSTILE 4.0/rand(0.9–1.1) at current pos; `dashing := true`;
  lookAt target; velocity := `(target − self) / 4` (3-D homing lunge). Then (regardless of target) sounds
  `terramity:bassy_thud` HOSTILE 2.0/1.2 and `entity.sniffer.searching` HOSTILE 4.0/1.0 at start pos; 100 puff
  particles at start y+1; visible again.
- t58 (guard): `dashing := false`; gravity on; velocity × 0.4.
- t68 (guard): `ultra_sniffer_teleport` HOSTILE 4.0/rand(0.9–1.1).
- t82: `timer := 30`.

#### 3.5.8 Flip (`UltraSnifferFlipProcedure`, phase 2) — EA 140
- t0: `entity.sniffer.happy` HOSTILE 4.0/1.4; noGravity.
- t33 (guard): invisible; teleport **in front of the target**: x,z of the clip-result block of
  `target.eye → target.eye + target.look × 4.5`, y = target.y. Sound `ultra_sniffer_teleport` HOSTILE 4.0/0.9–1.1.
- t37 (guard): lookAt target; visible.
- t48: `ultra_sniffer_teleport` HOSTILE 4.0/rand(1.2–1.5).
- t54 (guard): **8 telegraphed strikes** (`UltraSnifferFlipRandomCallProcedure`): each strike point =
  clip-result block of `eye → eye + look × rand(3.5,4.5)` (three independent random lengths for x, y, z) with
  x += rand(−1,1), y += rand(−4.5,−1.5), z += rand(−1,1). Marker: 3 `terramity:ultra_glint_no_gravity`
  (spread 0.05, speed 0.05). Then `UltraSnifferFlipDamageProcedure` at that point:
  - after randInt[0..10] ticks: sound `terramity:ultra_sniffer_punch` HOSTILE 3.0/rand(0.8–1.2);
  - after randInt[18..25] ticks: every LivingEntity ≠ boss in cube ±1.0: i-frames reset (`invulnerableTime = 0`),
    **90** damage (GENERIC, attacker = boss); a slash sound — roll randInt[1..3]: 1 → `terramity:slash1` PLAYERS;
    else re-roll: 2 → `slash2` PLAYERS; else `slash3` NEUTRAL; all vol 4.0, pitch rand(0.95–1.3); and
    randInt[5..7] `holy_glint` (spread 0.02, speed 0.4).
- t122 (guard): invisible. t123: (guard) `ultra_sniffer_teleport` sound; if target: teleport back to the captured
  start position; gravity on. t125: visible.
- t145: `timer := 30`.

#### 3.5.9 Counter (`UltraSnifferCounterProcedure`, phase 2) — EA 80
- t0: `entity.sniffer.searching` HOSTILE 2.0/0.7.
- t9 (guard): `super_sniffer_warp` HOSTILE 2.0/1.0; invisible; teleport **behind the target** (clip of
  `target.eye + target.look × −4.0`, y = target.y).
- t35: visible.
- t40 (guard): **10 strikes** (`UltraSnifferCounterRandomCallProcedure`): point = clip of `eye + look × rand(4,5)`
  (independent per axis) ±rand(−1,1) on x/z, y = **captured start y** + rand(1.0, 2.5); same marker particles and
  the same FlipDamage (90, i-frame reset, punch/slash sounds).
- t80: `timer := 35`.

#### 3.5.10 Final Kamehameha (`UltraSnifferFinalKamehamehaProcedure`, phase 2, HP < 33 %, once) — EA 480
- t0: `beam := true`; noGravity; `final_kamehameha := true` (never reset); sound
  `terramity:ultra_sniffer_extreme_sniff` HOSTILE 6.0/1.0.
- t16 (guard): `summon_ultra_sniffer` HOSTILE 6.0/0.7; velocity (0, 0.02, 0) (rises ≈1 block); t146 velocity 0.
- t145 (guard): `terramity:ultra_sniffer_beam_charge` HOSTILE 6.0/1.0.
- t220 (guard): `super_sniffer_beam_fire` HOSTILE 6.0/1.0; create `terramity:final_kamehameha` at
  `BlockPos(cur.x, cur.y+3, cur.z)`, owner = UUID, `maxLifeTime` **45.0**, `shouldSynchroRot`.
  (43 pulses ≈ 129 ticks, despawn ≈144 ticks after spawn.)
- t430: gravity on. t479: `beam := false`; `timer := 0`.

### 3.6 Death
Same as Super: on die texture `super_sniffer_base` (the Super's texture!) + `super_sniffer_death` NEUTRAL 5.0/1.0;
at deathTime 99: remove, XP, 100 `terramity:bomb_smoke` (spread 1, speed 0.2), sounds
`entity.generic.extinguish_fire` HOSTILE 2.0/1.0 and `minecraft:block.amethyst_block.break` HOSTILE 2.0/1.0, and
spawn a vanilla `minecraft:sniffer`.

---

## 4. Beam entities

Three EntityTypes share one design (`SnifferKamehamehaEntity`, `GalickGunEntity`, `FinalKamehamehaEntity`).
All three have the English name **"Sniffer Kamehameha"** in `en_us.json` (hence "several entities named Sniffer
Kamehameha"). Ids: `terramity:sniffer_kamehameha`, `terramity:galick_gun`, `terramity:final_kamehameha`.

- Base type `PathfinderMob` (MCreator artefact; re-implement as a plain `Entity` with GeckoLib, no AI, no health),
  MobCategory MONSTER, size **0 × 0**, tracking range 64. Attributes (irrelevant): speed 0.3, health 10, armor 0,
  damage 3, follow 16. XP 0. Persistence required. `noCulling`, `shouldRenderAtSqrDistance` < 256².
  `getDeltaMovement()` always returns ZERO and `setDeltaMovemen` is a no-op (typo — it does not override); noPhysics
  is set during `tick()`. Not pushable, no push/collision.
- `finalizeSpawn` → `<Beam>OnInitialEntitySpawnProcedure`: `setAnimation("ray_start")`; invulnerable; silent; noGravity.
  **Bug:** the Final Kamehameha's procedure checks `instanceof SnifferKamehamehaEntity`, so the Final beam never gets
  `ray_start`/`ray_end` — it only ever shows `ray_loop`. Fix in the port.
- Rotation: `getYRot()`/`getYHeadRot()` return `DATA_yaw` (int degrees), `getXRot()` returns `DATA_pitch` — so the
  beam direction = `getLookAngle()` computed from those ints.
- Synced data: `DATA_laser_length` int, `DATA_yaw` int, `DATA_pitch` int, `DATA_shouldSynchroRot` bool, texture.
- Persistent NBT (`getPersistentData`): `owner` (UUID string), `maxLifeTime` (double), `lifeTime` (double), `turnOff` (bool).
- `tickDeath` would remove at deathTime 20 (they never die).

### 4.1 Tick (`<Beam>OnEntityTickUpdateProcedure`, server only)
Let `P = (x,y,z)` = beam position at tick start, `L` = beam look vector (unit).
1. Resolve `owner` by UUID.
2. **Length**: step `count = 1 … 151`; stop at the first block at `P + L×count` that is non-air and not a LiquidBlock.
   (Fluids and air are passed through; max 151.)
3. If owner exists:
   - if owner is dead and not yet `turnOff`: `turnOff := true`, `maxLifeTime := lifeTime − 1` (shuts the beam).
   - if `shouldSynchroRot`: `DATA_yaw := (int) owner.yRot`, `DATA_pitch := (int) owner.xRot`; teleport the beam to
     `x = clipBlock(owner.eye → owner.eye + owner.look × 3).x + owner.vel.x`,
     `y = owner.y + owner.vel.y + owner.bbWidth`,
     `z = clipBlock(…).z + owner.vel.z` (block-integer x/z!).
     So the beam is glued to the boss's muzzle (≈3 blocks in front, one hitbox-width above its feet) and aims where the
     boss looks (the boss `lookAt`s the target's feet every tick → the beam tracks the target instantly).
4. `DATA_laser_length := (int)((distance(P, P+L×count) + 1) × 10)` → renderer length in blocks = `laser_length/10`.
5. Every 3 ticks (`tickCount % 3 == 0`): `lifeTime += 1`.
   - While `1 < lifeTime < maxLifeTime` (a **pulse**):
     - `d = laser_length / 10` (int division). For `c = 1 … d+1` along the beam: `ray = P + L×c` with a vertical
       offset `rayY = y + OFF + L.y×c` (OFF = 2 for kamehameha/final, 3 for galick); the sample centre is
       `(ray.x, rayY − OFF, ray.z)` i.e. exactly on the beam line.
       - every `c % STEP == 0`: all Entities (any type) in cube ±R of the sample centre, except the owner (or except
         the beam itself if ownerless), get `invulnerableTime := 0` and take `DMG` (GENERIC, direct = beam,
         causing = owner).
       - every `c`: `N` beam particles at the sample centre (speed rand 0.1–0.25, no spread).
     - If config MobGriefing: an explosion at `(lastRay.x + L.x×2, lastRayY + L.y×2, lastRay.z + L.z×2)` — note it uses
       `rayY` (OFF blocks above the line) — power `EXP`, no fire, `ExplosionInteraction.MOB`, source = owner.
     - 3 end-smoke particles at that point (spread 1,1,1, speed 0.1–0.25).
   - Else (lifeTime ≥ maxLifeTime): `setAnimation("ray_end")`; when `lifeTime > maxLifeTime + 2` → discard.

| | Sniffer Kamehameha | Galick Gun | Final Kamehameha |
|---|---|---|---|
| fired by | Super Sniffer (and the cut Kamehameha item) | Ultra Sniffer | Ultra Sniffer |
| maxLifeTime (pulses ×3 ticks) | 22 (20 pulses ≈ 60 t) | 15 (13 ≈ 39 t) | 45 (43 ≈ 129 t) |
| OFF (y offset) | 2 | 3 | 2 |
| damage STEP / cube R / DMG | every 4 blocks / ±2 / **8** | every 6 / ±3 / **25** | every 4 / ±4 / **32** |
| beam particle, N | `kamehameha_particle`, 4 | `galick_gun_particle`, 7 | `kamehameha_particle`, 4 |
| end explosion power EXP | 2.0 | 2.0 | **5.0** |
| end smoke | `blue_energy_smoke` | `purple_energy_smoke` | `blue_energy_smoke` |
| model X/Y scale | 4 | 6 | 12 |
| texture | `kamehameha.png` | `galick_gun.png` | `kamehameha.png` |

Damage notes: cubes overlap when `2R > STEP` (Final: every point covered twice → ~64 per pulse; Kamehameha cubes
touch → 8–16 per pulse). Because i-frames are reset per hit, all hits land. Every entity is hit (other mobs, items,
the Spirit Bomb is invulnerable). The beam starts damaging at 4/6 blocks from the muzzle — standing right at the
muzzle is safe.

### 4.2 Rendering (GeckoLib)
- Model `terramity:geo/sniffer_kamehameha.geo.json` (64×64), animation `terramity:animations/sniffer_kamehameha.animation.json`
  for all three. Bones: `center` (pivot 0,8,0) → `whole` (pivot 0,8,−8) → `body` (pivot 0,8,−16; cubes: a 32×32×0.001
  flat disc at z −8, and a 16×16×16 cube from z −24 to −8).
- `setCustomAnimations`: `whole.scaleX = whole.scaleY = 4/6/12`; `whole.scaleZ = laser_length / 10`;
  `center.rotX = headPitch°→rad`, `center.rotY = netHeadYaw°→rad` (aim).
- Renderer `scale = tickCount <= 1 ? 0 : 1` (`SnifferKamehamehaEntityVisualScaleProcedure`) — hides the first-frame pop.
  Shadow 0. Base render type `entityTranslucent(texture)` + a `GeoRenderLayer` re-rendering with `eyes(texture)` (glow),
  full-bright overlay — the beam is emissive.
- Texture by synced string: `textures/entities/<texture>.png` — `kamehameha` (default) / `galick_gun`.
- Animations: `ray_start` (0.48 s, play once on spawn), `ray_loop` (loop, default), `ray_end` (0.48 s, at end).
  Only `body` bone is animated (rotation/position/scale).

---

## 5. Spirit Bomb (`terramity:spirit_bomb`)
- `SpiritBombEntity extends PathfinderMob`, size **0 × 0**, tracking range 128. Attributes: speed 0.3, health 10,
  damage 0, follow 50. Immune to IN_FIRE, arrows, player-direct, potions/clouds, FALL, CACTUS, DROWN, LIGHTNING,
  EXPLOSION, TRIDENT, FALLING_ANVIL, DRAGON_BREATH, WITHER, WITHER_SKULL; also set invulnerable. Persistent, not
  pushable, `tickDeath` removes after 1 tick.
- finalizeSpawn (`SpiritBombOnInitialEntitySpawnProcedure`): sound `terramity:super_sniffer_spirit_bomb_start`
  HOSTILE 6.0/1.0; invulnerable; silent; noGravity.
- Tick (`SpiritBombOnEntityTickUpdateProcedure`, server only):
  - `tickCount < 120`: `SpiritBombParticlesProcedure` — 30 `terramity:laser` particles at random points in a ±48 cube
    with velocity `(centre − point)/16` (they stream into the bomb). **Bug:** called server-side via
    `level.addParticle`, so they never appear in the original. The port should spawn them (client side or via
    `sendParticles` with per-particle velocity).
  - If owner exists:
    - `tickCount == 140`: gravity on; velocity := `(owner.look.x × 2, owner.look.y × 0.8, owner.look.z × 2)` (thrown
      along the boss's aim; falls under normal living-entity physics, 0×0 hitbox lands on blocks).
    - `tickCount >= 140 && tickCount % 4 == 0` (11 pulses: 140,144…180): sound `entity.generic.explode` NEUTRAL 3.0/1.0;
      for every integer offset `(xi, i, zi)` in a radius-**15** sphere (`xi²+i²+zi² ≤ 225`): every Entity in cube ±0.5
      around `P + offset`, except the bomb and the owner, gets `invulnerableTime := 0` and **30** damage of type
      `terramity:energy` (no attacker). An entity touching several lattice cubes is hit several times per pulse
      (a player overlaps ~4–12 → 120–360 per pulse): effectively lethal anywhere inside the sphere.
      If config MobGriefing: each lattice block with `0 ≤ destroySpeed ≤ 8` is set to air (flags 3, no drops)
      — carves a ~30-block crater along the bomb's path. Port: do this once per pulse with a cheaper sweep, skip
      block entities.
    - `terramity:energy` damage type: exhaustion 0.1, scaling never, message id `energy`
      ("%1$s was wiped off the map" / "…was obliterated by %2$s").
  - `tickCount >= 180`: 500 `blue_energy_smoke` (spread 7,7,7, speed 0.5); discard.
- Render: `geo/spirit_bomb.geo.json` (128×128; bones `wholething` → `cube` 12×12×12, `bone2`/`bone3` crossed 20×20
  planes), texture `spirit_bomb.png`, `entityTranslucent` + `eyes` glow layer, scale 1.0, shadow 0.
  Animation `spirit_bomb.animation.json` → `idle` (16.32 s loop): `wholething` scale 0→**30** and position y 5 →
  −115.83 px over 8 s (easeInOutCubic) — the ball grows to ≈22 blocks across while sinking; `cube`, `bone2`, `bone3`
  spin. The bomb is alive only 180 ticks (9 s), so it is seen growing for 7 s and launched at ~full size.

---

## 6. Status effects used
- `terramity:entity_attacking` — see 2.6 (movement lock, hidden).
- `terramity:trembling` — camera shake on players: each tick yaw and pitch each jump ±`0.05 × min(remainingTicks, 40)`
  degrees (random sign). Hidden from GUI/inventory. No curative items.
- `terramity:tremor` — constant light shake: yaw and pitch ±0.2° per tick. Hidden.
  (Both mutate rotation server-side; port as a client camera-shake effect driven by the effect's remaining time.)
- Vanilla RESISTANCE / INSTANT_HEALTH / INVISIBILITY as above.

## 7. Custom particles (all `SimpleParticleType`, textures in `assets/terramity/textures/particle/`)
| id | lifetime | size (quadSize ×) | gravity | velocity × | render | sprite |
|---|---|---|---|---|---|---|
| `kamehameha_particle` | 16 | ×1.2, bbox 0.2 | 0 | 1.0 | LIT, full-bright, collides | random of 8 frames |
| `galick_gun_particle` | 16 | ×1.2 | 0 | 1.0 | LIT, full-bright | random of 8 |
| `holy_glint` | 16 | ×3 | 0 | 1.0 | LIT, full-bright | 8 frames |
| `ultra_glint` | 16 | ×3, bbox 1.0 | −0.9 (rises) | 1.0 | full-bright | 8 frames |
| `ultra_glint_no_gravity` | 16 | ×3 | 0 | 1.0 | full-bright | 8 frames |
| `shiny_glint` | 16 | ×3 | −0.9 | 1.0 | full-bright | 8 frames |
| `blue_energy_smoke` / `purple_energy_smoke` | 64 | scale = `age×0.33 + 6` | −0.12 | 0.05 | TRANSLUCENT, full-bright | single |
| `bomb_smoke` | 64 | `age×0.33 + 6`, fades last 60 t | +0.12 | 0.05 | TRANSLUCENT | single |
| `bomb_smoke_dark` | 64 | same, fades | −0.12 | 0.05 | TRANSLUCENT | single |
| `laser` | 12 | ×5 | 0 | 1.0 | full-bright | 6 frames by age (`age/2 % 6`) |
Vanilla: `sweep_attack` (shockwave ring), and the two unresolved puff/explosion particles (§0).

## 8. Drops (loot tables `data/terramity/loot_tables/entities/*.json`)
**Super Sniffer** (`super_sniffer.json`):
1. 3–4 rolls, equal weight: `minecraft:diamond`, `terramity:iridescent_shard`, `terramity:ruby`, `terramity:sapphire`,
   `terramity:topaz`, `terramity:onyx`.
2. 6–10 rolls: `terramity:accursed_soul`, `terramity:hermit_bean`.
3. 1 roll: `terramity:gaianite_cluster` ×2–3.
4. 1 roll: `terramity:cosmilite_upgrade_smithing_template` | `terramity:virentium_upgrade_smithing_template`.
5. 1 roll: one piece of `terramity:evil_king_armor_helmet|chestplate|leggings|boots` ("Evil King's Hat/Gi/Leggings/Boots").
6. 1 roll: `terramity:super_sniffers_pelt` | `terramity:guided_energy_blast` | `terramity:giant_sniffers_hoof`.
7. 1 roll: `terramity:music_sheet_of_the_legendary_super_sniffer`.
XP 300.

**Ultra Sniffer** (`ultra_sniffer.json`):
1. 16–18 rolls: `terramity:iridium_chunk`, `terramity:black_matter`, `terramity:prismatic_jewel`, `terramity:antiprism`.
2. 32–64 rolls: `terramity:hermit_bean`, `terramity:spectral_soul`.
3. 1 each: `terramity:hellspec_upgrade_smithing_template`, `terramity:conductite_upgrade_smithing_template`,
   `terramity:void_upgrade_smithing_template`.
4. 2 rolls: `terramity:ultra_sniffer_fur` | `terramity:ultra_sniffers_pelt` | `terramity:dragon_band` | `terramity:kamehameha`.
5. 1 roll: `terramity:music_sheet_of_the_omnipotent_ultra_sniffer`.
XP 2560.

### 8.1 What the sniffer-specific drops do (for the cut/keep decision)
- **Super Sniffer's Pelt** (`super_sniffers_pelt`, Curios accessory, stack 1, belt model/texture
  `textures/entities/super_sniffers_pelt.png`): dash key (default V) → ray up to 200 blocks (COLLIDER, sample box
  grows 1.5→11.5) to the first living entity looked at, teleport 3 blocks **behind** it (its own look × −3, its y),
  face it, Blindness 12 ticks, sound `super_sniffer_warp`. Dash cooldown 200 ticks on success / 40 on miss (×
  Agility Ring factor). Also an ingredient of `terramity:chaos_heart_ring` (with decayed_bedrock_dust, void_alloy,
  profanum, life_ring_plus).
- **Giant Sniffer's Hoof** (`giant_sniffers_hoof`, Curios, gauntlet model, `sniffer_hoof.png`): active key →
  effect `giant_sniffers_hoof_active_ability` 100 ticks; while active, the wearer's hits deal **×1.25** (tooltip says
  2×), launch the victim (`attacker.look.x, 2.0, attacker.look.z`), sound `super_sniffer_kill`. Cooldown 700 ticks.
- **Ultra Sniffer Fur** (`ultra_sniffer_fur`, Curios, epic): passive "Hyper Crit": any damage the wearer deals has a
  25 % chance (100 % under effect `ultra_sniffer_fur_guaranteed_crits`) to deal ×2, with `ultra_glint` burst and
  sound `terramity:hyper_crit`. Active: that effect for 200 ticks; cooldown 900.
- **Ultra Sniffer's Pelt** (`ultra_sniffers_pelt`, Curios, epic, belt model): dash → teleport 4 blocks along look
  (VISUAL clip), leaving 8 delayed strike points at the origin (each: punch sound after 0–10 t, then 12 damage in
  ±1 after 18–25 t, i-frames reset — same pattern as the boss's Flip). Dash cooldown 60.
- **Kamehameha** (`kamehameha`, epic weapon, GeckoLib item `geo/kamehameha.geo.json`): right-click → `beam_charge`
  sound, Slowness II 155 t, after 40 t spawns a `sniffer_kamehameha` beam owned by the player (`maxLifeTime` 25);
  item cooldown 300 ticks. The only non-boss user of the beam entity.
- **Guided Energy Blast** (`guided_energy_blast`, weapon → `guided_energy_blast_projectile`, 0.5×0.5): not used by
  the bosses.
- **Dragon Band** (`dragon_band`, ring accessory): +20 % damage; active: teleport behind nearest living entity in 64;
  cooldown 10 s.
- **Music sheets** (tag `terramity:music_sheets`, played with the Terramity ocarina): Legendary Super Sniffer →
  `terramity:amped` 600 ticks (×1.5 with "everlasting", +1 level with "bolstering", songID variants); Omnipotent Ultra
  Sniffer → teleports every living entity within a 32-block cube (+32 per variant) to the player.
- **Hermit Bean**: food 20 hunger / 14.4 saturation, always edible, Regeneration II 50 ticks.
- `super_sniffers_pelt`, `guided_energy_blast`, `giant_sniffers_hoof`, `evil_king_armor_*` are in tag
  `terramity:boss_drop` (accepted by the Gnome trader, `GnomeRightClickedOnEntityProcedure`).

### 8.2 Item ids belonging to content being cut
- Weapons: `terramity:kamehameha`, `terramity:guided_energy_blast` (+ entity `guided_energy_blast_projectile`).
- Armour: `terramity:evil_king_armor_helmet`, `…_chestplate`, `…_leggings`, `…_boots`.
- Accessories: `terramity:super_sniffers_pelt`, `terramity:giant_sniffers_hoof`, `terramity:ultra_sniffer_fur`,
  `terramity:ultra_sniffers_pelt`, `terramity:dragon_band` (and effects `giant_sniffers_hoof_active_ability`,
  `ultra_sniffer_fur_guaranteed_crits`).
- Ores / metals / gems / upgrade materials: `terramity:iridescent_shard`, `ruby`, `sapphire`, `topaz`, `onyx`,
  `gaianite_cluster`, `iridium_chunk`, `black_matter`, `prismatic_jewel`, `antiprism`, smithing templates
  `cosmilite_`, `virentium_`, `hellspec_`, `conductite_`, `void_upgrade_smithing_template`.
- Music sheets / ocarina: `terramity:music_sheet_of_the_legendary_super_sniffer`,
  `terramity:music_sheet_of_the_omnipotent_ultra_sniffer` (the ocarina itself is outside this content).
- Soul/consumables you may or may not keep: `terramity:accursed_soul`, `terramity:spectral_soul`, `terramity:hermit_bean`.
- Spawn eggs generated by MCreator: `super_sniffer_spawn_egg` (0x821E21 / 0xFFDA31), `ultra_sniffer_spawn_egg`
  (0x821E27 / 0x33CCFF), and eggs for the beams/bomb (`sniffer_kamehameha_`, `galick_gun_`, `final_kamehameha_`,
  `spirit_bomb_`, `guided_energy_blast_projectile_spawn_egg`) — the last five should not be ported.
- Recipe `chaos_heart_ring_recipe` depends on the pelt; `sniffer_egg_recipe` depends on `iridescent_shard` and `daemonium`.

---

## 9. GeckoLib assets and animation map
Boss files (`assets/terramity/`): `geo/super_sniffer.geo.json`, `geo/ultra_sniffer.geo.json` (256×256, identical
bone trees: `sniffer` › `upper` › `torso`/`neck` › `head` › `nose`…, legs `FrontRight/FRFore`, `FrontLeft/FLFore`,
`backLeft/BLFore`, `backRight/BRFore`, `legLeft/LKnee`, `legRight/RKnee`, `chest`, `belly`, `bone`, `bone2`);
`animations/super_sniffer.animation.json`, `animations/ultra_sniffer.animation.json`.
Textures (`textures/entities/`): Super `super_sniffer_base.png` (phase 1, and on death), `super_sniffer_super.png`
(phase 2); Ultra `ultra_sniffer_blue.png` (phase 1), `ultra_sniffer_ultra.png` (phase 2), `super_sniffer_base.png`
(on death). Render type `entityTranslucent`. Model `setCustomAnimations` sets bone `head` rotX/rotY from head
pitch / net head yaw.

Controllers (all transition 0):
- `movement`: if no procedure animation is active: `walk` (loop) when moving (or |limbSwingAmount| ≥ 0.15),
  else `death` if dying, else `idle` (loop).
- `attacking`: when the swing starts, play `attack` once (0.5 s); swing window 10 ticks.
- `procedure`: plays the animation named by `setAnimation(name)` once (synced via a string data accessor; MCreator's
  `EntityAnimationFactory` copies it into `animationprocedure` and resets the accessor to `"undefined"`); returns to
  `"empty"` when it finishes. Re-implement with GeckoLib triggerable animations.

| animation | length (s) | super | ultra | used by (procedure timing) |
|---|---|---|---|---|
| `idle` | 4.4583 loop | ✓ | ✓ | movement |
| `walk` | 1.375 loop | ✓ | ✓ | movement |
| `attack` | 0.5 | ✓ | ✓ | melee swing |
| `death` | 5.0 | ✓ | ✓ | dying (deathTime 99) |
| `transformation` | 10.5833 / 9.0 | ✓ | ✓ | phase change (210 / 180 t) |
| `stomp` | 2.0 | ✓ | ✓ | 40 t |
| `slam` | 4.0 / 2.875 | ✓ | ✓ | 80 / 57 t |
| `dash` | 3.4583 / 4.12 | ✓ | ✓ | 70 / 82 t |
| `uppercut` | 1.6667 | ✓ | ✓ | 33 t |
| `teleport` | 2.125 / 1.2917 | ✓ | ✓ | 40 / 32 t |
| `teleport_slam` | 5.0 / 3.72 | ✓ | ✓ | 100 / 76 t |
| `kamehameha` | 9.8333 | ✓ | | 195 t |
| `spirit_bomb` | 12.25 | ✓ | | 245 t |
| `spawn` | 11.0 | | ✓ | 220 t |
| `jump_kamehameha` | 8.92 | | ✓ | Galick Gun, 175 t |
| `final_kamehameha` | 24.0 | | ✓ | 480 t |
| `flip` | 6.72 | | ✓ | 145 t |
| `counter` | 4.0 | | ✓ | 80 t |
| `empty`, `empty_walk` | — | ✓ (both) | `empty_walk` | unused placeholders |
No sound or particle keyframes in any animation file; all effects are procedure-driven.

## 10. Sounds (`assets/terramity/sounds.json`, no subtitles except `poof`/`bassy_thud`)
| event | where it plays |
|---|---|
| `terramity:super_sniffer_extreme_sniff` | Super summon (3.0); stomp windup t13 (pitch 1.3 / Ultra 1.4); Kamehameha t0; Galick t0 |
| `terramity:super_sniffer_beam_charge` | Kamehameha t30; Galick t35; Kamehameha item |
| `terramity:super_sniffer_beam_fire` | all three beam spawns; Kamehameha item |
| `terramity:super_sniffer_warp` | Super teleport, teleport-slam, spirit-bomb hops, phase-change teleport; Ultra teleport, teleport-slam, counter; boss despawn; Super pelt |
| `terramity:super_sniffer_random` | Super phase change t76; Spirit Bomb t0; Ultra teleport-slam t0 |
| `terramity:super_sniffer_aura` | Super phase-2 loop / Ultra phase-1 loop, every 16 t |
| `terramity:super_sniffer_phase_transition` | Super phase change t162 |
| `terramity:super_sniffer_spirit_bomb_start` | Spirit Bomb entity spawn |
| `terramity:super_sniffer_kill` | per entity hit by uppercut; on kill; Giant Sniffer's Hoof |
| `terramity:super_sniffer_death` | both bosses on death |
| `terramity:summon_ultra_sniffer` | Ultra spawn; Final Kamehameha t16 (pitch 0.7); fur/music sheet |
| `terramity:ultra_sniffer_teleport` | Ultra dash, flip, phase change; pelt; music sheet |
| `terramity:ultra_sniffer_punch` | flip/counter strike telegraph |
| `terramity:ultra_sniffer_beam_charge` | Final Kamehameha t145 |
| `terramity:ultra_sniffer_extreme_sniff` | Final Kamehameha t0 |
| `terramity:massive_thud` | stomp/slam effects, Ultra landing cinematics |
| `terramity:bassy_thud` | Ultra dash t31 |
| `terramity:poof` | Super dash t30 |
| `terramity:slash1/2/3` | flip/counter strike landing |
| vanilla `entity.sniffer.idle/hurt/death/happy/searching`, `entity.iron_golem.step`, `entity.generic.explode`, `entity.generic.extinguish_fire`, `block.amethyst_block.break` | as listed above |
No boss music exists for either sniffer.

## 11. Procedure index
| class | role |
|---|---|
| `SuperSnifferSpawnProcProcedure` | event: sniffer struck by lightning → Super Sniffer |
| `SniffScalingProcedure` / `UltraSniffScalingProcedure` | finalizeSpawn: health from config + MP scaling (+ Ultra spawn cinematic) |
| `MultiplayerBossScalingProcedure` | shared MP health scaling |
| `SuperSnifferOnInitialEntitySpawnProcedure` | dead code |
| `Super/UltraSnifferOnEntityTickUpdateProcedure` | move scheduler, dash contact damage, lookAt, ambient FX |
| `Super/UltraSnifferPhaseOne/TwoConditionProcedure` | melee goal gates |
| `Super/UltraSnifferReturnPhaseTwoTimerProcedure` | move threshold 40 / 20 |
| `SnifferDeathProcProcedure` / `UltraSnifferDeathProcProcedure` | LivingDeathEvent: phase 1 → 2 |
| `SuperSnifferItIsStruckByLightningProcedure` | Super → Ultra |
| `Super/UltraSnifferStompProcedure` + `…StompEffectProcedure` | stomp |
| `Super/UltraSnifferSlamProcedure` + `…SlamEffectProcedure` | slam (effect also used by teleport-slam, Galick landing) |
| `Super/UltraSnifferDashProcedure`, `…UppercutProcedure`, `…TeleportProcedure`, `…TeleportSlamProcedure` | moves |
| `SuperSnifferKamehamehaProcedure`, `SuperSnifferSpiritBombProcedure` | Super beam / bomb |
| `UltraSnifferGalickGunProcedure`, `UltraSnifferFinalKamehamehaProcedure` | Ultra beams |
| `UltraSnifferFlipProcedure` + `…FlipRandomCallProcedure`, `UltraSnifferCounterProcedure` + `…CounterRandomCallProcedure`, `UltraSnifferFlipDamageProcedure` | telegraphed strikes |
| `SuperSnifferFollowupProcedure` | random stomp/slam follow-up — **never called** |
| `TeleportMathProcedure`, `MerlinTeleportRNGProcedure` | teleport next to target |
| `SuperSnifferWaveEffect`, `UltraSnifferWaveEffect` | ring shockwave |
| `SnifferKamehameha/GalickGun/FinalKamehamehaOnInitialEntitySpawnProcedure`, `…OnEntityTickUpdateProcedure`, `SnifferKamehamehaEntityVisualScaleProcedure` | beams |
| `SpiritBombOnInitialEntitySpawnProcedure`, `SpiritBombOnEntityTickUpdateProcedure`, `SpiritBombParticlesProcedure` | spirit bomb |
| `Super/UltraSnifferEntityDiesProcedure`, `…DeathTimeIsReachedProcedure` | death FX, vanilla sniffer respawn |
| `SuperSnifferThisEntityKillsAnotherOneProcedure`, `SuperSnifferDespawnProcedure` | kill sound / despawn after player death |
| `EntityAttackingEffectStartedappliedProcedure` / `…ExpiresProcedure` | movement lock |
| `TremblingOnEffectActiveTickProcedure`, `TremorOnEffectActiveTickProcedure` | camera shake |
| Item procedures (cut): `SuperSnifferPeltProcProcedure`, `UltraSniffersPeltVanish/RandomCall/DamageProcedure`, `GiantSniffersHoofActiveAbilityUseProc/ActiveProcProcedure`, `UltraSnifferFurAbility/ProcProcedure`, `KamehamehaRightclickedProcedure`, `LegendarySuperSnifferBuffProcedure`, `OmnipotentUltraSnifferBuffProcedure`, `BuffEffectUltraProcedure`, `HermitBeanPlayerFinishesUsingItemProcedure` | drops |

## 12. Port notes / known bugs to decide on
1. Final Kamehameha never plays `ray_start`/`ray_end` (wrong instanceof). Fix.
2. Spirit Bomb gathering particles are never shown (server-side `addParticle`). Fix.
3. Spirit Bomb lattice damage multi-hits (i-frames reset per lattice cube) and per-pulse 30-radius terrain wipe — very
   expensive (~14k block checks every 4 ticks) and lethal; do one sphere query per pulse, one hit per entity, and a
   bounded crater.
4. Shockwave uses falling blocks + `/fill air`, does not exclude bedrock/block entities; uses FALL damage (Super).
5. Uppercut (Super) and all beams hit every Entity type (items, item frames, boats): restrict to LivingEntity/hurtable.
6. Ultra teleport-slam and Galick landing leave `dashing` on for up to ~43 ticks after landing (lingering 105-damage aura).
7. Beam origin uses block-integer x/z of a 3-block clip — jitter of up to 1 block; use the exact clip point.
8. Moves are scheduled with a global server-tick queue holding entity references; if the boss unloads or dies
   mid-move the callbacks still run (most are guarded by `health > 0`). Port as an in-entity state machine
   (current move + tick counter) so it saves/loads and stops cleanly.
9. Armor 60 and knockback resistance 6 exceed vanilla attribute caps (30 / 1.0).
10. MP scaling jump at 2 players (×2.334) is a formula quirk (`1 + 0.667n` applied only when n > 1).
11. The Super's phase-2 heal and both phase changes rely on infinite INSTANT_HEALTH ticking (§0).
12. `/title` and `/particle` are run as commands; use packets/`sendParticles` directly.
