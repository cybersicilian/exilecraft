package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Seasonal Winter Giant ({@code exile_legends:winter_giant}, #3381): walks toward the biggest winter settlement in range
 * and smashes built structures blocking its path.
 */
public class WinterGiantEntity extends Monster {
    private static final float SMASH_RESISTANCE = 6.0F;
    private static final double STOP_RADIUS_SQR = 25.0;
    private static final int SMASH_INTERVAL = 15;

    @Nullable private BlockPos townTarget;

    public WinterGiantEntity(EntityType<? extends WinterGiantEntity> type, Level level) {
        super(type, level);
        this.xpReward = 85;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 180.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 14.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
                .add(Attributes.SCALE, 2.8);
    }

    public void setTownTarget(@Nullable BlockPos target) {
        this.townTarget = target == null ? null : target.immutable();
    }

    @Nullable
    public BlockPos townTarget() {
        return townTarget;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, TownspersonEntity.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel serverLevel)) return;
        if (tickCount % 10 == 0) {
            serverLevel.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() * 0.6, getZ(),
                    4, 0.8, 1.4, 0.8, 0.01);
        }
        if (townTarget == null) return;
        if (getTarget() == null && getNavigation().isDone()
                && distanceToSqr(Vec3.atBottomCenterOf(townTarget)) > STOP_RADIUS_SQR) {
            getNavigation().moveTo(townTarget.getX() + 0.5, townTarget.getY(), townTarget.getZ() + 0.5, 1.0);
        }
        if (tickCount % SMASH_INTERVAL == 0 && EventHooks.canEntityGrief(serverLevel, this)) {
            smashAhead(serverLevel, townTarget);
        }
    }

    /** Breaks up to two built blocks along the giant's stride toward {@code goal} (no bedrock/obsidian). */
    boolean smashAhead(ServerLevel level, BlockPos goal) {
        double dx = goal.getX() + 0.5 - getX();
        double dz = goal.getZ() + 0.5 - getZ();
        if (dx * dx + dz * dz < 1e-4) return false;
        Direction facing = Direction.getNearest(dx, 0.0, dz);
        BlockPos base = blockPosition().relative(facing);
        int broken = 0;
        for (int dy = 0; dy <= 3 && broken < 2; dy++) {
            for (BlockPos candidate : new BlockPos[]{base.above(dy), base.above(dy).relative(facing)}) {
                BlockState state = level.getBlockState(candidate);
                if (state.isAir() || !state.getFluidState().isEmpty()) continue;
                float hardness = state.getDestroySpeed(level, candidate);
                if (hardness < 0.0F || state.getBlock().getExplosionResistance() > SMASH_RESISTANCE) continue;
                level.destroyBlock(candidate, true, this);
                broken++;
                if (broken >= 2) break;
            }
        }
        if (broken > 0) {
            level.playSound(null, base, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.2F, 0.7F);
            level.sendParticles(ParticleTypes.SNOWFLAKE, base.getX() + 0.5, base.getY() + 1.5, base.getZ() + 0.5,
                    12, 0.5, 0.8, 0.5, 0.04);
            return true;
        }
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (townTarget != null) {
            tag.putInt("TownTargetX", townTarget.getX());
            tag.putInt("TownTargetY", townTarget.getY());
            tag.putInt("TownTargetZ", townTarget.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TownTargetX") && tag.contains("TownTargetY") && tag.contains("TownTargetZ")) {
            townTarget = new BlockPos(tag.getInt("TownTargetX"), tag.getInt("TownTargetY"), tag.getInt("TownTargetZ"));
        }
    }
}
