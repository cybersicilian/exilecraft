package com.cybersicilian.exile_frontier.boss.archon;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A pattern the Count took (docs/bosses/22-archon.md § The Count): a frost outline holding where someone stood, which
 * one hit from anyone breaks, melee or shot (his own takes {@link #hitsToBreak} hits of 1 or more). What it holds of its
 * owner (health, fire, Rime, facing) lives in {@link ArchonPatterns}; this is the thing in the room that is struck.
 *
 * <p>Never saved: a Count in progress is lost with an unload, as the patterns' Put back would be. Drawn for now as rime
 * particles over its box (the frost-tinted player model is #3112's art).
 */
public class ArchonPattern extends Entity {
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(ArchonPattern.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(ArchonPattern.class, EntityDataSerializers.FLOAT);

    private @Nullable UUID owner;
    private int hitsLeft = 1;
    private boolean broken;

    public ArchonPattern(EntityType<? extends ArchonPattern> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static ArchonPattern of(ServerLevel level, Entity who, int hitsToBreak) {
        ArchonPattern p = new ArchonPattern(com.cybersicilian.exile_frontier.registry.FrontierRegistries.ARCHON_PATTERN.get(), level);
        p.owner = who.getUUID();
        p.hitsLeft = Math.max(1, hitsToBreak);
        p.entityData.set(WIDTH, who.getBbWidth());
        p.entityData.set(HEIGHT, who.getBbHeight());
        p.moveTo(who.getX(), who.getY(), who.getZ(), who.getYRot(), who.getXRot());
        p.refreshDimensions();
        level.addFreshEntity(p);
        return p;
    }

    @Nullable UUID owner() {
        return owner;
    }

    boolean broken() {
        return broken || isRemoved();
    }

    /** Shatters it (struck, or its owner died, or the put-back spent it). */
    void shatter() {
        if (broken) return;
        broken = true;
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() / 2, getZ(), 30,
                    getBbWidth() / 2, getBbHeight() / 3, getBbWidth() / 2, 0.08);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2F, 1.6F); // boss.archon.pattern_break to come
        }
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WIDTH, 0.6F);
        builder.define(HEIGHT, 1.8F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WIDTH.equals(key) || HEIGHT.equals(key)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(entityData.get(WIDTH), entityData.get(HEIGHT));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && tickCount % 4 == 0) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() / 2, getZ(), 3,
                    getBbWidth() / 3, getBbHeight() / 3, getBbWidth() / 3, 0.0);
        }
    }

    @Override
    public boolean isPickable() {
        return !broken;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return !broken;
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    /** Any hit of 1 or more counts; one breaks a player's, {@link #hitsLeft} break his. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || broken || amount < 1.0F || isInvulnerableTo(source)) return false;
        if (--hitsLeft <= 0) shatter();
        else if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() / 2, getZ(), 8, 0.4, 0.6, 0.4, 0.05);
        }
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
