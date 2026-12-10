package com.cybersicilian.exile_scp.leech;

import com.cybersicilian.exile_scp.specimen.Specimen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * EX-004 Power leech: a slug from the echo worlds that eats electricity. Its one verb is the drain: it smells a
 * block that holds FE (an Oritech machine, a battery, a powered belt, anything that offers NeoForge's energy
 * capability) within {@link LeechRules#SEEK_RANGE}, crawls to it, latches on and draws
 * {@link LeechRules#DRAIN_PER_TICK} FE a tick, mending as it feeds, so a base with one goes dim until it is hunted
 * down. It crackles and sparks while it feeds. A blow knocks it loose; it lets go of a flat battery by itself.
 * It bites only what hurts it. Numbers in {@link LeechRules}.
 */
public class PowerLeechEntity extends Specimen {
    private static final EntityDataAccessor<Boolean> LATCHED =
            SynchedEntityData.defineId(PowerLeechEntity.class, EntityDataSerializers.BOOLEAN);

    private BlockPos food;
    private int starving;
    private int stored;

    public PowerLeechEntity(EntityType<? extends PowerLeechEntity> type, Level level) {
        super(type, level);
        this.xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, LeechRules.HEALTH)
                .add(Attributes.MOVEMENT_SPEED, LeechRules.SPEED)
                .add(Attributes.ATTACK_DAMAGE, LeechRules.BITE)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LATCHED, false);
    }

    /** Whether it is latched on and feeding (synced, for the renderer). */
    public boolean isLatched() { return entityData.get(LATCHED); }

    /** The powered block it is after or feeding from, or null. */
    public BlockPos food() { return food; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getTarget() != null) {
            letGo();
            return;
        }
        if (food == null) {
            if (tickCount % LeechRules.SEEK_EVERY == 0) food = smell();
            return;
        }
        IEnergyStorage storage = storageAt(level(), food);
        if (storage == null) {
            letGo();
            return;
        }
        if (position().distanceTo(Vec3.atCenterOf(food)) > LeechRules.LATCH_REACH) {
            if (isLatched()) entityData.set(LATCHED, false);
            if (tickCount % 10 == 0) getNavigation().moveTo(food.getX() + 0.5, food.getY(), food.getZ() + 0.5, 1.0);
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(Vec3.atCenterOf(food));
        if (!isLatched()) entityData.set(LATCHED, true);
        int drawn = feedFrom(storage);
        starving = drawn > 0 ? 0 : starving + 1;
        if (starving > LeechRules.STARVE_TICKS) {
            letGo();
            return;
        }
        if (drawn > 0 && tickCount % 10 == 0 && level() instanceof ServerLevel server) {
            Vec3 at = Vec3.atCenterOf(food);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.4, 0.4, 0.4, 0.05);
            playSound(SoundEvents.BEEHIVE_WORK, 0.6F, 1.8F);
        }
    }

    /**
     * One tick of feeding: draws up to {@link LeechRules#DRAIN_PER_TICK} FE from {@code storage} and mends one health
     * for every {@link LeechRules#FE_PER_HEALTH} drawn. Returns the FE drawn.
     */
    public int feedFrom(IEnergyStorage storage) {
        int drawn = storage.extractEnergy(LeechRules.DRAIN_PER_TICK, false);
        stored += drawn;
        while (stored >= LeechRules.FE_PER_HEALTH) {
            stored -= LeechRules.FE_PER_HEALTH;
            heal(1.0F);
        }
        return drawn;
    }

    private void letGo() {
        food = null;
        starving = 0;
        if (isLatched()) entityData.set(LATCHED, false);
    }

    /** The nearest block entity within {@link LeechRules#SEEK_RANGE} that holds FE it can draw, or null. */
    private BlockPos smell() {
        int r = LeechRules.SEEK_RANGE;
        BlockPos here = blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int cx = SectionPos.blockToSectionCoord(here.getX() - r); cx <= SectionPos.blockToSectionCoord(here.getX() + r); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(here.getZ() - r); cz <= SectionPos.blockToSectionCoord(here.getZ() + r); cz++) {
                if (!level().hasChunk(cx, cz)) continue;
                LevelChunk chunk = level().getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    double d = pos.distSqr(here);
                    if (d > (double) r * r || d >= bestDist) continue;
                    IEnergyStorage s = storageAt(level(), pos);
                    if (s != null && s.canExtract() && s.getEnergyStored() > 0) {
                        best = pos.immutable();
                        bestDist = d;
                    }
                }
            }
        }
        return best;
    }

    /** The FE store of the block at {@code pos}, read from any side, or null. */
    public static IEnergyStorage storageAt(Level level, BlockPos pos) {
        IEnergyStorage s = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (s != null) return s;
        for (Direction d : Direction.values()) {
            s = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, d);
            if (s != null) return s;
        }
        return null;
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.BEEHIVE_WORK; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT_SMALL; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH_SMALL; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (food != null) tag.put("food", NbtUtils.writeBlockPos(food));
        tag.putInt("stored", stored);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        food = NbtUtils.readBlockPos(tag, "food").orElse(null);
        stored = tag.getInt("stored");
    }

    /** Natural spawns: low and dark like any monster. */
    public static boolean checkSpawn(EntityType<PowerLeechEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                     BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }
}
