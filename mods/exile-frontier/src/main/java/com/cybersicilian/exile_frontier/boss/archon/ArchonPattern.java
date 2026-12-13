package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
 * <p>Never saved: a Count in progress is lost with an unload, as the patterns' Put back would be. A player's is drawn
 * as their own model and skin in blue-white frost ({@code client/ArchonPatternRenderer}), each limb as dark as it was
 * hurt at the Take ({@link #injury}); his own stays rime particles over its box (a frost cast of his model is art to
 * come).
 */
public class ArchonPattern extends Entity {
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(ArchonPattern.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(ArchonPattern.class, EntityDataSerializers.FLOAT);
    /** Whose it is, for the client's frost cast of them (empty: his own). */
    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(ArchonPattern.class, EntityDataSerializers.OPTIONAL_UUID);
    /** How hurt each of its owner's six parts was at the Take: four bits a part ({@link BodyPart}'s order), 0 whole to 15. */
    private static final EntityDataAccessor<Integer> LIMBS =
            SynchedEntityData.defineId(ArchonPattern.class, EntityDataSerializers.INT);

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
        if (who instanceof net.minecraft.world.entity.player.Player) p.entityData.set(OWNER, Optional.of(who.getUUID()));
        p.moveTo(who.getX(), who.getY(), who.getZ(), who.getYRot(), who.getXRot());
        p.refreshDimensions();
        level.addFreshEntity(p);
        return p;
    }

    @Nullable UUID owner() {
        return owner;
    }

    /** Client and server: the player it is a cast of, or null for his own. */
    public @Nullable UUID cast() {
        return entityData.get(OWNER).orElse(null);
    }

    /** Client and server: how hurt {@code part} was at the Take, 0 (whole) to 1 (broken). */
    public float injury(BodyPart part) {
        return (entityData.get(LIMBS) >> (part.ordinal() * 4) & 15) / 15.0F;
    }

    /** The Take's per-limb health, for the cast's look; without part health every limb shows the hearts' share lost. */
    void limbs(@Nullable BodyHealth body, float hearts) {
        entityData.set(LIMBS, pack(body, hearts));
    }

    /** Four bits a part: its injury in fifteenths, rounded up so any hurt at all shows. */
    static int pack(@Nullable BodyHealth body, float hearts) {
        int packed = 0;
        for (BodyPart part : BodyPart.values()) {
            double injury = body == null ? 1.0 - Math.max(0.0F, Math.min(1.0F, hearts)) : body.injury(part);
            packed |= Math.min(15, (int) Math.ceil(injury * 15.0 - 1.0E-6)) << (part.ordinal() * 4);
        }
        return packed;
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
            com.cybersicilian.exile_frontier.boss.fx.BossSound.play(level, position(), ArchonRig.S_PATTERN_BREAK, 1.2F, 1.0F);
        }
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WIDTH, 0.6F);
        builder.define(HEIGHT, 1.8F);
        builder.define(OWNER, Optional.empty());
        builder.define(LIMBS, 0);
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
