package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TraitBalance;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.house.Sleep;
import com.cybersicilian.exile_core.pickpocket.Pickpocket;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What the boons do that the levers can't say (docs/characters.md § Boons): each is a feat whose effects name its verb
 * ({@code exile/characters/feats.json}). Those that live elsewhere: {@code weatherwise}, {@code sure_footed} and
 * {@code overreach} (asked as feats), {@link #PACKRAT} (storage.InventoryLock), {@link #POLYGLOT} (tongue.Hearing),
 * {@link #HARDY} (house.Sleep), {@link #THICK_SKIN} and {@link #LIGHT_STEP} (mixin.character), {@link #DIVER}
 * ({@code client/CharacterSenses}) and {@link #NIGHT_EYES} ({@link CharacterVerbs}). {@link #SHALLOW_GRAVE} is shared
 * with Exile Frontier's Wake Hall ({@link #rose}).
 */
public final class BoonVerbs {
    /** See by moonlight, outdoors at night. */
    static final String NIGHT_EYES = "night_eyes";
    /** See far under water (and hold a breath longer, a lever). */
    public static final String DIVER = "diver";
    /** One more inventory row. */
    public static final String PACKRAT = "packrat";
    /** Tongues learned twice as fast. */
    public static final String POLYGLOT = "polyglot";
    /** A night's sleep rests you anywhere. */
    public static final String HARDY = "hardy_traveller";
    /** Brush and webs don't hold you. */
    public static final String THICK_SKIN = "thick_skin";
    /** Plates, tripwires and crops don't feel you. */
    public static final String LIGHT_STEP = "light_step";
    /** Sleep with monsters near; wake when one comes. */
    static final String LIGHT_SLEEPER = "light_sleeper";
    /** Never nauseous, blinded or darkened. */
    static final String UNSHAKEN = "unshaken";
    /** Crouched still, a trail of motes points to your bed. */
    static final String WAYFINDER = "wayfinder";
    /** A kill gives the group its stamina back, once a minute. */
    static final String RALLY = "rally";
    /** Lightning fills Resonance instead of hurting. */
    static final String RESONANT_BODY = "resonant_body";
    /** Bare-handed blows hit hard and stagger. */
    static final String BAREHANDED = "barehanded";
    /** A foe landed on takes the fall. */
    static final String HARD_LANDING = "hard_landing";
    /** Crouched still, foes hardly see you. */
    static final String STOCK_STILL = "stock_still";
    /** Wild animals never turn on you unprovoked. */
    static final String BEAST_FRIEND = "beast_friend";
    /** A tamed animal about to die goes home instead, once a day. */
    static final String LOYAL_BEASTS = "loyal_beasts";
    /** Sneak and use an empty hand to light campfires and candles. */
    static final String FLINT_FINGERS = "flint_fingers";
    /** The kind of foe that last killed you shows through walls. */
    static final String GRUDGE = "grudge";
    /** Blasts you set off don't hurt you. */
    static final String SAPPER = "sapper";
    /** What you hold stays with you when you die. */
    static final String DEATH_GRIP = "death_grip";
    /** Dropped items come to you. */
    static final String MAGPIE = "magpie";
    /** While you burn, what you strike burns (and fire hurts less, a lever). */
    static final String FIRE_BLOODED = "fire_blooded";
    /** Empty-handed, arrows from in front are caught. */
    static final String ARROW_CATCHER = "arrow_catcher";
    /** A killing blow drops you only if you don't kill a foe in time, once a day. */
    static final String LAST_STAND = "last_stand";
    /** Food never sickens you: no food poisoning (a lever) and no Hunger from raw or rotten meat. */
    static final String IRON_STOMACH = "iron_stomach";
    /** You rise within 32 blocks of where you died, and no bed or anchor takes your spawn. */
    static final String SHALLOW_GRAVE = "shallow_grave";

    static final String WARD = "ward_of_faith";
    private static final String HARD_HEAD = "hard_headed", FROST_BEARD = "frost_beard";
    static final int RALLY_EVERY = 20 * 60, CATCH_EVERY = 40, STAND_TICKS = 20 * 6, STAGGER_TICKS = 30, STAGGER_EVERY = 20 * 4;
    static final double RALLY_RANGE = 12, GRUDGE_RANGE = 32, MAGPIE_RANGE = 5, SLEEP_WATCH = 16;
    /** How far from the death a shallow grave may be; looked for from {@link #GRAVE_AWAY} out first, then nearer. */
    static final int GRAVE_REACH = 32, GRAVE_AWAY = 6, GRAVE_DEPTH = 24;
    static final float STAND_LEFT = 6f, FIRE_SECONDS = 4f;
    private static final List<Holder<MobEffect>> SHAKES = List.of(MobEffects.CONFUSION, MobEffects.BLINDNESS, MobEffects.DARKNESS);
    private static final String GRUDGE_TAG = "exile_core:grudge", STAND_TAG = "exile_core:last_stand", GRIP_TAG = "exile_core:death_grip",
            HOME_TAG = "exile_core:went_home", GRAVE_TAG = "exile_core:shallow_grave";

    /** A pending stand and the day's use are distinct. Both belong to the saved body. */
    private static final String STAND_UNTIL = "exile_core:stand_until";

    private static long standUntil(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(STAND_UNTIL);
    }

    /** Still pending on the expiry tick until the server resolves the fall. */
    static boolean pendingStand(ServerPlayer p) {
        return standUntil(p) != 0;
    }

    /** Where a shallow grave was dug for whom, from the respawn's choosing until it has been read. */
    private static final Map<UUID, Vec3> GRAVES = new ConcurrentHashMap<>();

    private static boolean has(Player p, String verb) { return Characters.has(p, verb); }

    /** What the player keeps through death, per character. */
    static CompoundTag kept(Player p) {
        CompoundTag all = p.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    // ---- once a second -----------------------------------------------------------------------------------------------

    static void tick(ServerPlayer p) {
        if (p.tickCount % 100 == 0 && has(p, RESONANT_BODY) && ResonancePool.amount(p) < ResonancePool.capacity(p)
                && p.level().canSeeSky(p.blockPosition().above()) && Sky.thunderingAt(p.level(), p.blockPosition())) {
            ResonancePool.add(p, 1);
        }
        if (has(p, WARD)) ward(p);
        if (has(p, FROST_BEARD) && p.getTicksFrozen() > 0) p.setTicksFrozen(0);
        if (has(p, WAYFINDER) && CharacterVerbs.still(p)) pointHome(p);
        if (has(p, LIGHT_SLEEPER) && p.isSleeping() && !has(p, "heavy_sleeper") && hunted(p)) p.stopSleepInBed(true, true);
    }

    /** Hold the relevant tool to search. Share the player's private outline with other senses. */
    static List<LivingEntity> scout(ServerPlayer p) {
        if (!p.isShiftKeyDown()) return List.of();
        boolean people = has(p, OddVerbs.SILVER_TONGUE)
                && (RoleMaterials.writingSurface(p.getMainHandItem()) || p.getMainHandItem().is(Items.WRITABLE_BOOK));
        boolean vermin = has(p, OddVerbs.TERRIER);
        boolean grave = has(p, SHALLOW_GRAVE) && p.level().getBlockState(p.blockPosition().below()).is(BlockTags.DIRT);
        if (!people && !vermin && !grave) return List.of();
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(people ? 24 : 12),
                m -> m.isAlive() && !(m instanceof Player) && (people && m.getType().is(Pickpocket.TOWNSFOLK) && m.distanceToSqr(p) <= 576
                        || m.distanceToSqr(p) <= 144 && (vermin && m.getType().is(OddVerbs.VERMIN)
                        || grave && m.getType().is(EntityTypeTags.UNDEAD))));
    }

    /** Standing firm needs a hand committed to the grip. */
    @SubscribeEvent
    public void onKnockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && has(p, DEATH_GRIP) && p.isCrouching()
                && !p.getMainHandItem().isEmpty() && StrikeVerbs.ready(p, DEATH_GRIP)) {
            e.setCanceled(true);
            StrikeVerbs.spend(p, DEATH_GRIP, 20 * 6);
            Cue.motes(p.serverLevel(), p.position(), ParticleTypes.CRIT, 4, 0.3);
        }
    }

    /** A held candle lets the penitent burn off one curse. The ward doesn't consume the candle. */
    private static void ward(ServerPlayer p) {
        if (!CharacterVerbs.still(p) || !p.getMainHandItem().is(Items.CANDLE) || !StrikeVerbs.ready(p, WARD)) return;
        if (p.removeEffect(MobEffects.WITHER) || p.removeEffect(MobEffects.POISON)) {
            StrikeVerbs.spend(p, WARD, 20 * 30);
            Cue.burst(p.serverLevel(), p.position().add(0, 1, 0), SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.4f, ParticleTypes.FLAME, 5);
        }
    }

    private static boolean hunted(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SLEEP_WATCH), m -> m.getTarget() == p).isEmpty();
    }

    /** Motes only this player sees, a few blocks of the way to its bed. */
    private static void pointHome(ServerPlayer p) {
        BlockPos bed = Houses.bed(p, p.level().dimension());
        if (bed != null) pointTo(p, bed, ParticleTypes.END_ROD);
    }

    static void pointTo(ServerPlayer p, BlockPos target, net.minecraft.core.particles.SimpleParticleType particle) {
        Vec3 from = p.position().add(0, 0.8, 0), way = Vec3.atCenterOf(target).subtract(from);
        if (way.length() < 2) return;
        Vec3 step = way.normalize();
        for (int i = 2; i <= 12; i++) {
            Vec3 at = from.add(step.scale(i * 0.5));
            p.serverLevel().sendParticles(p, particle, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** Before the first death, the recent attacker. Afterwards, every nearby mob of the killer's kind. */
    static List<LivingEntity> grudged(ServerPlayer p) {
        if (!has(p, GRUDGE)) return List.of();
        EntityType<?> kind = EntityType.byString(kept(p).getString(GRUDGE_TAG)).orElse(null);
        if (kind == null && p.getLastHurtByMob() instanceof Mob attacker && attacker.isAlive()
                && attacker.level() == p.level() && attacker.distanceToSqr(p) <= GRUDGE_RANGE * GRUDGE_RANGE) {
            return List.of(attacker);
        }
        if (kind == null) return List.of();
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(GRUDGE_RANGE),
                l -> l.getType() == kind && l.isAlive() && l.distanceTo(p) <= GRUDGE_RANGE);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        long until = standUntil(p);
        if (until != 0 && p.level().getGameTime() >= until) {
            fall(p);
            return;
        }
        if (!p.isSpectator() && p.tickCount % 2 == 0 && has(p, MAGPIE) && p.isAlive()) gather(p);
    }

    /** Gather every item within reach once its vanilla pickup delay has elapsed. */
    private static void gather(ServerPlayer p) {
        Vec3 to = p.position().add(0, 0.7, 0);
        for (ItemEntity item : p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(MAGPIE_RANGE),
                i -> i.isAlive() && !i.hasPickUpDelay() && i.distanceToSqr(p) <= MAGPIE_RANGE * MAGPIE_RANGE)) {
            Vec3 way = to.subtract(item.position());
            item.setDeltaMovement(way.normalize().scale(0.35));
            item.hasImpulse = true;
        }
    }

    // ---- sleep, senses, hands ----------------------------------------------------------------------------------------

    /** After the storm sleep has had its say: monsters near don't keep a light sleeper up. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onTrySleep(CanPlayerSleepEvent e) {
        if (e.getProblem() == Player.BedSleepingProblem.NOT_SAFE && has(e.getEntity(), LIGHT_SLEEPER)) e.setProblem(null);
    }

    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Holder<MobEffect> effect = e.getEffectInstance().getEffect();
        boolean shaken = SHAKES.stream().anyMatch(effect::is) && has(p, UNSHAKEN);
        // a meal's own effects land while it is still in hand (LivingEntity.eat adds them before the bite is taken)
        boolean meal = effect.is(MobEffects.HUNGER) && p.isUsingItem() && p.getUseItem().has(DataComponents.FOOD) && has(p, IRON_STOMACH);
        if (shaken || meal) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent
    public void onLight(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        if (e.getHand() != InteractionHand.MAIN_HAND || !p.isSecondaryUseActive() || !p.getMainHandItem().isEmpty() || !has(p, FLINT_FINGERS)) return;
        BlockState s = e.getLevel().getBlockState(e.getPos());
        if (!CampfireBlock.canLight(s) && !CandleBlock.canLight(s) && !CandleCakeBlock.canLight(s)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(p instanceof ServerPlayer sp)) return;
        sp.level().setBlockAndUpdate(e.getPos(), s.setValue(BlockStateProperties.LIT, true));
        sp.level().playSound(null, e.getPos(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
    }

    @SubscribeEvent
    public void onTrample(BlockEvent.FarmlandTrampleEvent e) {
        if (e.getEntity() instanceof Player p && has(p, LIGHT_STEP)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onLightning(EntityStruckByLightningEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !has(p, RESONANT_BODY)) return;
        e.setCanceled(true);
        ResonancePool.add(p, ResonancePool.capacity(p));
    }

    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof Player p) || !has(p, BEAST_FRIEND)) return;
        LivingEntity beast = e.getEntity();
        boolean wild = (beast instanceof Animal || beast instanceof WaterAnimal) && !(beast instanceof Enemy)
                && !(beast instanceof TamableAnimal t && t.isTame());
        if (wild && beast.getLastHurtByMob() != p) e.setCanceled(true);
    }

    // ---- a fight -----------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onHarm(LivingIncomingDamageEvent e) {
        DamageSource src = e.getSource();
        if (e.getEntity() instanceof ServerPlayer p) {
            boolean mine = src.is(DamageTypeTags.IS_EXPLOSION) && src.getEntity() == p && has(p, SAPPER);
            boolean standing = standUntil(p) > p.level().getGameTime() && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
            boolean braced = src.is(DamageTypeTags.IS_EXPLOSION) && has(p, SAPPER) && p.isCrouching()
                    && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && StrikeVerbs.ready(p, SAPPER);
            if (mine || standing || braced) {
                if (braced && !mine && !standing) {
                    StrikeVerbs.spend(p, SAPPER, 20 * 20);
                    Cue.motes(p.serverLevel(), p.position(), ParticleTypes.CRIT, 8, 0.4);
                }
                e.setCanceled(true);
                return;
            }
        }
    }

    static boolean bare(ServerPlayer p) {
        return p.getMainHandItem().isEmpty() && has(p, BAREHANDED);
    }

    @SubscribeEvent
    public void onHit(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0 || !e.getEntity().isAlive()) return;
        ServerPlayer p = StrikeVerbs.swing(e.getSource());
        LivingEntity struck = e.getEntity();
        if (p == null || p == struck) return;
        if (bare(p) && !struck.getType().is(Tags.EntityTypes.BOSSES) && StrikeVerbs.ready(p, BAREHANDED)) {
            StrikeVerbs.spend(p, BAREHANDED, STAGGER_EVERY);
            com.cybersicilian.exile_core.skills.CombatBalance.stagger(struck, STAGGER_TICKS, 2, 1);
        }
        if (p.fallDistance > 0 && !p.onGround()
                && has(p, HARD_HEAD) && struck instanceof Mob mob && mob instanceof Enemy && !p.isAlliedTo(mob)
                && !mob.getType().is(Tags.EntityTypes.BOSSES) && StrikeVerbs.ready(p, HARD_HEAD)) {
            StrikeVerbs.spend(p, HARD_HEAD, 20 * 10);
            mob.knockback(1.2, p.getX() - mob.getX(), p.getZ() - mob.getZ());
            Cue.burst(p.serverLevel(), mob.position(), SoundEvents.GOAT_RAM_IMPACT, 0.7f, 1f, ParticleTypes.CRIT, 6);
        }
        if (p.isCrouching()
                && p.getMainHandItem().isEmpty() && has(p, FLINT_FINGERS) && struck instanceof Enemy
                && !struck.fireImmune() && !struck.isInWaterRainOrBubble() && StrikeVerbs.ready(p, FLINT_FINGERS)) {
            StrikeVerbs.spend(p, FLINT_FINGERS, 20 * 8);
            struck.igniteForSeconds(3);
            Cue.burst(p.serverLevel(), struck.position(), SoundEvents.FLINTANDSTEEL_USE, 0.7f, 1f, ParticleTypes.FLAME, 5);
        }
        if (p.isOnFire() && has(p, FIRE_BLOODED) && !struck.fireImmune() && !struck.isInWaterRainOrBubble()
                && StrikeVerbs.ready(p, FIRE_BLOODED)) {
            StrikeVerbs.spend(p, FIRE_BLOODED, 20 * 6);
            struck.igniteForSeconds(FIRE_SECONDS);
        }
    }

    // Resolve protection (including Dismount Roll) before transferring any harm.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !has(p, HARD_LANDING)) return;
        float harm = (e.getDistance() - (float) p.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)) * e.getDamageMultiplier();
        float impact = TraitBalance.landing(harm);
        if (impact <= 0) return;
        LivingEntity under = null;
        for (LivingEntity l : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.5, 0.8, 0.5),
                l -> l != p && l.isAlive() && !l.isAlliedTo(p) && !(l instanceof Player o && !p.canHarmPlayer(o)))) {
            if (under == null || l.distanceToSqr(p) < under.distanceToSqr(p)) under = l;
        }
        if (under == null) return;
        e.setDamageMultiplier(e.getDamageMultiplier() / 2);
        under.hurt(new StrikeVerbs.Technique(p), impact);
        Cue.burst(p.serverLevel(), p.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.7f, ParticleTypes.CRIT, 12);
    }

    @SubscribeEvent
    public void onArrow(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow arrow) || !(e.getRayTraceResult() instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof ServerPlayer p) || arrow.getOwner() == p || !p.getMainHandItem().isEmpty() || !has(p, ARROW_CATCHER)) return;
        if (!StrikeVerbs.ready(p, ARROW_CATCHER) || arrow.getDeltaMovement().normalize().dot(p.getLookAngle()) > -0.3) return;
        StrikeVerbs.spend(p, ARROW_CATCHER, CATCH_EVERY);
        e.setCanceled(true);
        if (arrow.pickup == AbstractArrow.Pickup.ALLOWED) p.getInventory().placeItemBackInInventory(arrow.getPickupItemStackOrigin().copy());
        arrow.discard();
        p.swing(InteractionHand.MAIN_HAND, true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.PLAYERS, 0.8f, 1.4f);
    }

    // ---- death -------------------------------------------------------------------------------------------------------

    /** After a cat's life and before anything acts on the death: one more stand, or a beast sent home. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onDying(LivingDeathEvent e) {
        if (e.isCanceled() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (e.getEntity() instanceof ServerPlayer p) {
            long today = Sleep.today(p);
            CompoundTag kept = kept(p);
            if (!has(p, LAST_STAND) || pendingStand(p) || !RescuePolicy.available(e, p)
                    || kept.contains(STAND_TAG) && kept.getLong(STAND_TAG) == today) return;
            kept.putLong(STAND_TAG, today);
            kept.putLong(STAND_UNTIL, p.level().getGameTime() + STAND_TICKS);
            RescuePolicy.save(e, p, 1f, RescuePolicy.Source.LAST_STAND);
            Cue.burst(p.serverLevel(), p.position().add(0, 1, 0), SoundEvents.RAVAGER_ROAR, 0.8f, 1.3f, ParticleTypes.ANGRY_VILLAGER, 8);
        } else if (e.getEntity() instanceof TamableAnimal beast && beast.getOwner() instanceof ServerPlayer owner && has(owner, LOYAL_BEASTS)) {
            if (sendHome(beast, owner)) e.setCanceled(true);
        }
    }

    private static boolean sendHome(TamableAnimal beast, ServerPlayer owner) {
        long today = Sleep.today(owner);
        CompoundTag tag = beast.getPersistentData();
        if (tag.contains(HOME_TAG) && tag.getLong(HOME_TAG) == today) return false;
        BlockPos bed = Houses.bed(owner, beast.level().dimension());
        if (bed == null || !beast.level().getBlockState(bed).is(net.minecraft.tags.BlockTags.BEDS)) return false;
        tag.putLong(HOME_TAG, today);
        beast.setHealth(Math.max(1f, beast.getMaxHealth() / 4));
        beast.clearFire();
        Vec3 to = Vec3.atBottomCenterOf(bed).add(0, 0.6, 0);
        beast.teleportTo(to.x, to.y, to.z);
        beast.setTarget(null);
        beast.getNavigation().stop();
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        if (e.isCanceled()) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || p == e.getEntity()) return;
        if ((e.getEntity() instanceof Enemy || e.getEntity() instanceof Player)
                && standUntil(p) > p.level().getGameTime() && !p.isAlliedTo(e.getEntity())) {
            kept(p).remove(STAND_UNTIL);
            ExileBody.keepAlive(p, STAND_LEFT);
            Cue.motes(p.serverLevel(), p.position().add(0, 1, 0), ParticleTypes.HEART, 5, 0.3);
        }
        if (has(p, RALLY) && StrikeVerbs.ready(p, RALLY)) {
            StrikeVerbs.spend(p, RALLY, RALLY_EVERY);
            for (ServerPlayer near : p.serverLevel().players()) if (near.distanceTo(p) <= RALLY_RANGE) Stamina.refill(near);
            p.level().playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 4f, 1.2f);
        }
    }

    private static void fall(ServerPlayer p) {
        kept(p).remove(STAND_UNTIL);
        if (p.isAlive()) p.hurt(p.damageSources().source(DamageTypes.GENERIC_KILL), Float.MAX_VALUE);
    }

    /** A death nothing took back: the killer's kind is remembered, and the held thing kept from the drops. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDead(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p)) return;
        kept(p).remove(STAND_UNTIL);
        if (e.getSource().getEntity() instanceof LivingEntity killer && !(killer instanceof Player)) {
            kept(p).putString(GRUDGE_TAG, EntityType.getKey(killer.getType()).toString());
        }
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty() || !has(p, DEATH_GRIP) || p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        p.getPersistentData().put(GRIP_TAG, held.save(p.registryAccess()));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    @SubscribeEvent
    public void onClone(PlayerEvent.Clone e) {
        CompoundTag was = e.getOriginal().getPersistentData();
        if (!e.isWasDeath() || !was.contains(GRIP_TAG)) return;
        ItemStack.parse(e.getEntity().registryAccess(), was.getCompound(GRIP_TAG)).ifPresent(e.getEntity().getInventory()::add);
        was.remove(GRIP_TAG);
    }

    // ---- a shallow grave ----------------------------------------------------------------------------------------------

    /**
     * Last, after the house has claimed its home (Houses) and a cell has had its say (Commons' Jail): a bed or anchor
     * takes no spawn. The bed still makes the house a home; only the waking place stays where you fall. A wisp leaves it.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSetSpawn(PlayerSetSpawnEvent e) {
        if (e.isForced() || e.getNewSpawn() == null || !(e.getEntity() instanceof ServerPlayer p) || !has(p, SHALLOW_GRAVE)) return;
        e.setCanceled(true);
        Vec3 at = Vec3.atCenterOf(e.getNewSpawn()).add(0, 0.4, 0);
        p.serverLevel().sendParticles(p, ParticleTypes.SOUL, true, at.x, at.y, at.z, 3, 0.2, 0.1, 0.2, 0.01);
    }

    /**
     * Before a lich's phylactery or a sleeper's own landing (both later, and they win): the dead rise in a safe spot
     * within {@link #GRAVE_REACH} blocks of the death, in its dimension. Rootless still bites: one rise, then sleep
     * before the next death. No spot (the void, a lava sea) and the pod takes them as usual.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRespawnPosition(PlayerRespawnPositionEvent e) {
        if (e.isFromEndFight() || !(e.getEntity() instanceof ServerPlayer p) || !has(p, SHALLOW_GRAVE)) return;
        GlobalPos died = p.getLastDeathLocation().orElse(null);
        ServerLevel level = died == null ? null : p.server.getLevel(died.dimension());
        if (level == null) return;
        CompoundTag kept = kept(p);
        if (has(p, FlawVerbs.ROOTLESS) && kept.getBoolean(GRAVE_TAG)) return;
        Vec3 at = graveNear(level, died.pos());
        if (at == null) return;
        if (has(p, FlawVerbs.ROOTLESS)) kept.putBoolean(GRAVE_TAG, true);
        e.setDimensionTransition(new DimensionTransition(level, at, Vec3.ZERO, p.getYRot(), 0f, DimensionTransition.DO_NOTHING));
        e.setCopyOriginalSpawnPosition(false);   // a spawn set before the boon was had goes too
        GRAVES.put(p.getUUID(), at);
    }

    /** A rootless body's grave is good again once it has slept. */
    @SubscribeEvent
    public void onWake(PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !e.wakeImmediately() && p.isSleepingLongEnough()) kept(p).remove(GRAVE_TAG);
    }

    /**
     * Whether this respawn rose from a shallow grave rather than at a bed or the world spawn. Exile Frontier's Wake Hall
     * asks, so the death still counts an Iteration but the pod doesn't take the body back. Only while respawning.
     */
    public static boolean rose(ServerPlayer p) {
        Vec3 at = GRAVES.get(p.getUUID());
        return at != null && p.position().distanceToSqr(at) < 4;
    }

    /** After every other respawn handler: the earth gives the body back, with a sound of roots and a few souls. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRespawned(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean rose = rose(p);
        GRAVES.remove(p.getUUID());
        if (rose) Cue.burst(p.serverLevel(), p.position().add(0, 0.3, 0), SoundEvents.ROOTED_DIRT_BREAK, 1f, 0.7f, ParticleTypes.SOUL, 10);
    }

    /**
     * Where to rise: a spot a player can stand on, safe underfoot, within {@link #GRAVE_REACH} blocks of the death.
     * Looked for from {@link #GRAVE_AWAY} blocks out first (what killed you is still standing there), nearest first,
     * then closer in; in each column the death's own height first, then a little above or below it, then down to
     * {@link #GRAVE_DEPTH} blocks under it. Null when none.
     */
    static Vec3 graveNear(ServerLevel level, BlockPos died) {
        int top = level.getMaxBuildHeight() - 2, bottom = level.getMinBuildHeight() + 1;
        BlockPos from = new BlockPos(died.getX(), Math.max(bottom, Math.min(top, died.getY())), died.getZ());
        Vec3 near = null;
        for (int r = GRAVE_AWAY; r <= GRAVE_REACH && near == null; r++) near = ring(level, from, r, top, bottom, false);
        for (int r = 0; r < GRAVE_AWAY && near == null; r++) near = ring(level, from, r, top, bottom, false);
        if (near == null && !level.dimensionType().hasCeiling() && died.getY() < bottom) {
            // fell out of the world: the open ground nearest above the fall, if any is in reach across
            for (int r = 0; r <= GRAVE_REACH && near == null; r++) near = ring(level, from, r, top, bottom, true);
        }
        return near;
    }

    /**
     * The first spot to stand on around the square ring {@code r} blocks out from {@code from}, or null. On the
     * {@code surface}, each column's top only, and the reach is counted across, not down (a fall out of the world).
     */
    private static Vec3 ring(ServerLevel level, BlockPos from, int r, int top, int bottom, boolean surface) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > GRAVE_REACH * GRAVE_REACH) continue;
                int x = from.getX() + dx, z = from.getZ() + dz;
                if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, from.getY(), z))) continue;
                int ground = surface ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : 0;
                int mid = surface ? ground : from.getY(), up = surface ? 0 : 4, down = surface ? 1 : GRAVE_DEPTH;
                for (int i = 0; i <= up + down; i++) {   // the death's own height first, then a step up, a step down...
                    int dy = i <= 2 * up ? (i % 2 == 1 ? (i + 1) / 2 : -i / 2) : up - i;
                    int y = mid + dy;
                    if (y > top || y < bottom) continue;
                    at.set(x, y, z);
                    if (!surface && from.distSqr(at) > GRAVE_REACH * GRAVE_REACH) continue;
                    if (level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty()) continue;   // nothing underfoot
                    Vec3 spot = DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, at, true);
                    if (spot != null) return spot;
                }
            }
        }
        return null;
    }

    /** A stand doesn't outlast the player leaving it. */
    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && pendingStand(p)) fall(p);
    }
}
