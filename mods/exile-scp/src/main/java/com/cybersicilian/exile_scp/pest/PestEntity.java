package com.cybersicilian.exile_scp.pest;

import com.cybersicilian.exile_scp.specimen.Specimen;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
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
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * EX-003 Pest: a rodent from the echo worlds that bred in the order's cells and now runs in packs through the dark.
 * Its one verb is the swarm: the moment one pest takes prey (it sees a player, or something hurts it), every pest
 * within {@link PestRules#RALLY_RANGE} that has none takes the same prey. A volatile pest (the {@code volatile}
 * mutation) bursts when it dies, so a volatile pack is a minefield that runs at you. It never spawns in a village:
 * it is not the settlement rat. Numbers in {@link PestRules}.
 */
public class PestEntity extends Specimen {
    public PestEntity(EntityType<? extends PestEntity> type, Level level) {
        super(type, level);
        this.xpReward = 2;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, PestRules.HEALTH)
                .add(Attributes.MOVEMENT_SPEED, PestRules.SPEED)
                .add(Attributes.ATTACK_DAMAGE, PestRules.BITE)
                .add(Attributes.FOLLOW_RANGE, PestRules.SIGHT);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, PestRules.CHASE, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Taking new prey rallies the pack: each pest near that has no prey takes the same. */
    @Override
    public void setTarget(LivingEntity target) {
        boolean fresh = target != null && target != getTarget();
        super.setTarget(target);
        if (fresh && !level().isClientSide()) rally(target);
    }

    private void rally(LivingEntity prey) {
        for (PestEntity other : level().getEntitiesOfClass(PestEntity.class, getBoundingBox().inflate(PestRules.RALLY_RANGE),
                p -> p != this && p.isAlive() && p.getTarget() == null && p != prey)) {
            other.joinRally(prey);
        }
        playSound(SoundEvents.SILVERFISH_AMBIENT, 1.0F, 1.8F);
    }

    /** Joining a rally does not relay it: the caller defines the range of this swarm. */
    private void joinRally(LivingEntity prey) {
        super.setTarget(prey);
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SILVERFISH_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SILVERFISH_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SILVERFISH_DEATH; }

    @Override
    public float getVoicePitch() { return 1.6F + random.nextFloat() * 0.2F; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SILVERFISH_STEP, 0.1F, 1.6F);
    }

    /** Natural spawns: low and dark like any monster, and never inside a village. */
    public static boolean checkSpawn(EntityType<PestEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                     BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        if (pos.getY() >= PestRules.MAX_SPAWN_Y || !Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        return !level.getLevel().structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE).isValid();
    }
}
