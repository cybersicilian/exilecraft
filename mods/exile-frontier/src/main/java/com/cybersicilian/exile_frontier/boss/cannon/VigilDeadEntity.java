package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * One of the Vigil's dead (docs/stellar-cannon.md § The acolytes, #1961): Maserrinth's followers, who went to the pole
 * to wait for the Cannon's eruption, died waiting and wait still. They ignore the living entirely: no target, no
 * answer to a blow, nothing dropped and nothing learned from killing one. When the Cannon has fired
 * ({@link CannonShot#FLAG}) each goes up as ash, whenever it is next awake. Drawn by the shared look kit
 * ({@link Wearer}); {@link VigilDead} keeps the city's roll of them.
 */
public abstract class VigilDeadEntity extends PathfinderMob implements Wearer {
    private static final EntityDataAccessor<Boolean> KNEELING =
            SynchedEntityData.defineId(VigilDeadEntity.class, EntityDataSerializers.BOOLEAN);
    private static final String SLOT = "VigilSlot";
    /** Ticks between looks at whether the Cannon has fired. */
    private static final int LISTEN_EVERY = 40;
    /** Its place on the Vigil's roll ({@link VigilDead}); -1 for one that was not stationed (a test's, a command's). */
    private int slot = -1;

    protected VigilDeadEntity(EntityType<? extends VigilDeadEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 96.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KNEELING, false);
    }

    /** Whether it kneels (the client's model reads this). */
    public boolean kneeling() {
        return entityData.get(KNEELING);
    }

    void kneel(boolean kneeling) {
        if (kneeling() != kneeling) {
            entityData.set(KNEELING, kneeling);
        }
    }

    int slot() {
        return slot;
    }

    void slot(int slot) {
        this.slot = slot;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % LISTEN_EVERY == 0 && level() instanceof ServerLevel level
                && FoundryData.get(level.getServer()).hasFlag(CannonShot.FLAG)) {
            goUp();
        }
    }

    /** Rises as ash with the shot, and is gone. */
    void goUp() {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 1.0, getZ(), 80, 0.3, 0.9, 0.3, 0.02);
            level.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.0, getZ(), 40, 0.3, 0.9, 0.3, 0.02);
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0, getZ(), 12, 0.2, 0.8, 0.2, 0.08);
        }
        discard();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            VigilDead.fell(level, this);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(SLOT, slot);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        slot = tag.contains(SLOT) ? tag.getInt(SLOT) : -1;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public UUID lookSeed() {
        return getUUID();
    }

    /** The Systema names them as what they are now, not as the people they were. */
    @Override
    public boolean namedBySpecies() {
        return false;
    }
}
