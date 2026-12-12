package com.cybersicilian.exile_wilderness.entity.cavern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import net.minecraft.world.phys.Vec3;

/**
 * Larvikite Golem: a heavy monolithic guardian of the Larvikite Caverns.
 *
 * <p>Signature verb — <b>Crossed-Arm Frontal Guard</b>: raises its stone forearms across its chest for
 * {@link #GUARD_TICKS} ticks, absorbing 80% of blows from a 120-degree frontal arc while leaving its flanks and back
 * exposed.
 */
public class LarvikiteGolem extends Monster {
    public static final int GUARD_TICKS = 55;
    public static final int GUARD_COOLDOWN = 95;

    private static final EntityDataAccessor<Boolean> GUARDING =
            SynchedEntityData.defineId(LarvikiteGolem.class, EntityDataSerializers.BOOLEAN);

    private int guardTimer;
    private int guardCooldown;

    public LarvikiteGolem(EntityType<? extends LarvikiteGolem> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 46.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
                .add(Attributes.FOLLOW_RANGE, 18.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GUARDING, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public boolean guarding() {
        return entityData.get(GUARDING);
    }

    public void raiseGuard() {
        entityData.set(GUARDING, true);
        guardTimer = GUARD_TICKS;
        playSound(SoundEvents.IRON_GOLEM_STEP, 1.0F, 0.6F);
    }

    public void lowerGuard() {
        entityData.set(GUARDING, false);
        guardTimer = 0;
        guardCooldown = GUARD_COOLDOWN;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (guardCooldown > 0) guardCooldown--;
        LivingEntity target = getTarget();
        if (guarding()) {
            if (target != null) {
                getLookControl().setLookAt(target, 18.0F, 18.0F);
            }
            getNavigation().stop();
            if (--guardTimer <= 0) {
                lowerGuard();
            }
            return;
        }
        if (target != null && target.isAlive() && guardCooldown <= 0) {
            double distSq = distanceToSqr(target);
            if (distSq >= 6.25 && distSq <= 81.0 && hasLineOfSight(target) && random.nextInt(18) == 0) {
                raiseGuard();
            }
        }
    }

    /** True when {@code sourcePos} lies inside the golem's 120-degree frontal guard cone. */
    public boolean isInFrontalCone(Vec3 sourcePos) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot).normalize();
        Vec3 toSource = new Vec3(sourcePos.x - getX(), 0.0, sourcePos.z - getZ());
        if (toSource.lengthSqr() < 1.0E-4) return false;
        return forward.dot(toSource.normalize()) >= 0.45;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Vec3 origin = source.getSourcePosition();
        if (origin == null && source.getEntity() != null) {
            origin = source.getEntity().position();
        }
        if (guarding() && origin != null && !source.is(DamageTypeTags.BYPASSES_SHIELD)
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isInFrontalCone(origin)) {
            playSound(SoundEvents.ANVIL_PLACE, 0.55F, 1.4F);
            if (level() instanceof ServerLevel server) {
                Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(0.6);
                server.sendParticles(ParticleTypes.CRIT, getX() + fwd.x, getY() + 1.35, getZ() + fwd.z,
                        6, 0.15, 0.15, 0.15, 0.1);
            }
            return super.hurt(source, amount * 0.2F);
        }
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && !guarding() && guardCooldown <= 0
                && origin != null && isInFrontalCone(origin)) {
            raiseGuard();
        }
        return hit;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (guarding()) return false;
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.push(0.0, 0.28, 0.0);
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 0.7F);
        }
        return hit;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    public static boolean checkSpawnRules(EntityType<LarvikiteGolem> type, ServerLevelAccessor level,
                                          MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && pos.getY() < 48
                && Monster.isDarkEnoughToSpawn(level, pos, random)
                && checkMonsterSpawnRules(type, level, reason, pos, random);
    }
}
