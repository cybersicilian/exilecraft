package com.cybersicilian.exile_scp.specimen;

import com.cybersicilian.exile_scp.mutation.Mutation;
import com.cybersicilian.exile_scp.mutation.MutationEffects;
import com.cybersicilian.exile_scp.mutation.Mutations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * A specimen: a creature from the echo worlds. It carries the mutation of the place it spawned in (synced, so the
 * client can draw the mutated texture) and runs that mutation's rules from its own tick, hurt, hit and death.
 * Subclasses add the specimen's behaviour and call {@link #landHit} when their attack connects.
 */
public abstract class Specimen extends Monster {
    private static final EntityDataAccessor<String> MUTATION =
            SynchedEntityData.defineId(Specimen.class, EntityDataSerializers.STRING);

    protected Specimen(EntityType<? extends Specimen> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MUTATION, "");
    }

    /** The mutation's id, or the empty string for the plain form. */
    public String mutationId() { return entityData.get(MUTATION); }

    /** The loaded mutation (server side), or null for the plain form. */
    public Mutation mutation() { return Mutations.get(mutationId()); }

    public void setMutation(Mutation m) { entityData.set(MUTATION, m == null ? "" : m.id()); }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
        if (mutationId().isEmpty()) {
            setMutation(Mutations.pickFor(level.getLevel(), getType(), blockPosition(), random));
        }
        return out;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide()) MutationEffects.tick(this, mutation());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide()) return false;
        float after = MutationEffects.incoming(mutation(), source, amount);
        if (after <= 0) return false;
        boolean hurt = super.hurt(source, after);
        if (hurt) MutationEffects.hurtBy(this, mutation(), source);
        return hurt;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) landHit(living);
        return hit;
    }

    /** Call when this specimen's attack (a bite, a grip) lands, so the mutation's on-hit rule runs. */
    protected void landHit(LivingEntity target) {
        MutationEffects.hitLanded(this, mutation(), target);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        MutationEffects.died(this, mutation(), source);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!mutationId().isEmpty()) tag.putString("mutation", mutationId());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(MUTATION, tag.getString("mutation"));
    }
}
