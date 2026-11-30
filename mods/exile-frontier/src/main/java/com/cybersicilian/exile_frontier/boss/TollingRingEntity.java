package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Tolling Ring, the first Frontier boss: a floating ring of cracked bronze bells that wakes on clear nights.
 *
 * <p>Phase one: it circles its target and tolls. A toll is telegraphed a second early (a low bell and sparks at
 * your feet); anyone standing on the ground when it lands takes a shockwave, so you jump it. Phase two (half
 * health): four bells break off and hunt you, and the ring takes a fifth of the damage while any of them still
 * ring. It passes through walls, so it can't be walled out, and it fades at dawn. Its death sets the
 * {@code boss/tolling_ring} world flag, which starts Starfall craters and lets the Verdant move in.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: two more bells break off,
 * and every toll rings twice, the echo landing just after you come down from the first. In a Hollow world it
 * learns your timing: after a toll everyone cleared, the next one lands a little late.
 */
public class TollingRingEntity extends Monster {
    public static final String FLAG = "boss/tolling_ring";
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(TollingRingEntity.class, EntityDataSerializers.INT);
    private static final int TELEGRAPH_TICKS = 20;
    /** Dissonant: the echo toll lands this long after the first, about when a jump comes down. */
    private static final int ECHO_TICKS = 13;

    /** Hollow seals the fight in (#183). */
    private final ArenaSeal seal = new ArenaSeal(32.0);
    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true);
    private int tollTimer;
    private int fadeTicks;
    /** Ticks until the echo toll, or 0 for none. */
    private int echoIn;
    /** Hollow: extra ticks the next toll waits, learned from a toll everyone jumped. */
    private int lateBy;

    /** Entity event: the telegraph, a second before the toll. Starts the swing. */
    private static final byte TOLL_EVENT = 70;

    // Client-side animation states, read by the model.
    public final AnimationState idleAnimation = new AnimationState();
    public final AnimationState tollAnimation = new AnimationState();
    public final AnimationState breakAnimation = new AnimationState();

    public TollingRingEntity(EntityType<? extends TollingRingEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0; // No vanilla XP in this pack; Exile Core grants character XP on boss kills.
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 320.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** The boss bar, for tests. */
    ServerBossEvent bossBar() {
        return bossEvent;
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    /** Whether a bell is still on the hoop, or is falling away in the break-off animation. */
    public boolean bellShown(int bell) {
        int phase = phase();
        if (phase < TollingRingBells.brokenAt(bell)) {
            return true;
        }
        return phase == TollingRingBells.brokenAt(bell) && breakAnimation.isStarted()
                && breakAnimation.getAccumulatedTime() < (long) (TollingRingBells.BREAK_SECONDS * 1000.0F);
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
        if (level().isClientSide) {
            idleAnimation.startIfStopped(tickCount);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        // A phase change after spawn snaps bells off; one loaded already broken just shows fewer.
        if (PHASE.equals(key) && level().isClientSide && tickCount > 0) {
            breakAnimation.start(tickCount);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TOLL_EVENT) {
            tollAnimation.start(tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        seal.tick(this, Resonance.hollow(level().getServer()));
        ServerLevel level = (ServerLevel) level();

        if (level.isDay()) {
            // It fades with the dawn: rises and is gone, and has to be called again another night.
            setDeltaMovement(getDeltaMovement().scale(0.9).add(0, 0.06, 0));
            if (++fadeTicks > 100) {
                level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 60, 2, 1, 2, 0.05);
                discard();
            }
            return;
        }
        fadeTicks = 0;

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }

        double angle = tickCount * Math.PI / 90.0; // once around every 180 ticks
        double radius = phase() == 1 ? 9.0 : 6.0;
        Vec3 goal = target.position().add(Math.cos(angle) * radius, 7.0, Math.sin(angle) * radius);
        Vec3 toGoal = goal.subtract(position());
        setDeltaMovement(getDeltaMovement().scale(0.7)
                .add(toGoal.normalize().scale(Math.min(0.35, toGoal.length() * 0.1))));
        getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            entityData.set(PHASE, 2);
            playSound(SoundEvents.BELL_RESONATE, 4.0F, 0.6F);
            spawnBells(level, target, TollingRingBells.breakingIn(2));
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            entityData.set(PHASE, 3);
            playSound(SoundEvents.BELL_RESONATE, 5.0F, 0.4F);
            spawnBells(level, target, TollingRingBells.breakingIn(3));
        }

        int period = phase() == 1 ? 70 : 50;
        tollTimer++;
        if (tollTimer == period - TELEGRAPH_TICKS) {
            telegraph(level);
        }
        if (tollTimer >= period + lateBy) {
            boolean allCleared = toll(level);
            lateBy = Resonance.hollow(level.getServer()) && allCleared ? 4 + random.nextInt(8) : 0;
            tollTimer = 0;
            if (phase() >= 3) {
                echoIn = ECHO_TICKS;
            }
        }
        if (echoIn > 0 && --echoIn == 0) {
            toll(level);
        }
    }

    private Iterable<Player> playersInReach() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(18.0, 24.0, 18.0),
                p -> !p.isCreative() && !p.isSpectator());
    }

    private void telegraph(ServerLevel level) {
        playSound(SoundEvents.BELL_BLOCK, 3.0F, 0.5F);
        level.broadcastEntityEvent(this, TOLL_EVENT);
        for (Player p : playersInReach()) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8.0;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + Math.cos(a) * 1.5, p.getY() + 0.1,
                        p.getZ() + Math.sin(a) * 1.5, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Rings a toll. Returns true if anyone was in reach and nobody was caught on the ground. */
    private boolean toll(ServerLevel level) {
        playSound(SoundEvents.BELL_BLOCK, 5.0F, 0.8F);
        float damage = phase() == 1 ? 6.0F : 8.0F;
        boolean anyone = false;
        boolean caught = false;
        for (Player p : playersInReach()) {
            anyone = true;
            if (p.onGround()) {
                caught = true;
                p.hurt(damageSources().mobAttack(this), damage);
                level.sendParticles(ParticleTypes.SONIC_BOOM, p.getX(), p.getY() + 0.5, p.getZ(), 1, 0, 0, 0, 0);
            }
        }
        return anyone && !caught;
    }

    private void spawnBells(ServerLevel level, LivingEntity target, int count) {
        for (int i = 0; i < count; i++) {
            TollingBellEntity bell = FrontierRegistries.TOLLING_BELL.get().create(level);
            if (bell == null) {
                continue;
            }
            double a = i * Math.PI * 2.0 / count;
            bell.moveTo(getX() + Math.cos(a) * 3.0, getY(), getZ() + Math.sin(a) * 3.0, 0.0F, 0.0F);
            bell.setTarget(target);
            level.addFreshEntity(bell);
        }
    }

    private boolean bellsRinging() {
        return !level().getEntitiesOfClass(TollingBellEntity.class, getBoundingBox().inflate(48.0)).isEmpty();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (phase() >= 2 && !level().isClientSide && bellsRinging()) {
            amount *= 0.2F;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.tolling_ring.defeated"), false);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.setName(Resonance.barName(this));
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("Phase")));
        if (hasCustomName()) {
            bossEvent.setName(Resonance.barName(this));
        }
    }
}
