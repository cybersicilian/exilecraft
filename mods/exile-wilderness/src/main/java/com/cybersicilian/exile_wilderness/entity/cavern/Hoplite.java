package com.cybersicilian.exile_wilderness.entity.cavern;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * Hoplite: an ancient skeletal spearman of the Marble Galleries in plumed Corinthian bronze and round hoplon shield.
 *
 * <p>Signature verb — <b>Javelin Volley &amp; Hoplon Phalanx</b>: at medium range (5 to 18 blocks) he plants his feet,
 * cocks back his throwing arm, and hurls a {@link ThrownJavelin}; in close quarters (or while advancing between casts)
 * he locks his round shield before him, turning frontal arrows aside while closing to thrust.
 */
public class Hoplite extends Monster implements RangedAttackMob {
    public static final int THROW_WINDUP = 16;
    public static final int THROW_COOLDOWN = 52;

    private static final EntityDataAccessor<Boolean> SHIELD_UP =
            SynchedEntityData.defineId(Hoplite.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WINDING_THROW =
            SynchedEntityData.defineId(Hoplite.class, EntityDataSerializers.BOOLEAN);

    private int throwWindup;
    private int throwCooldown;
    private int meleeCooldown;

    public Hoplite(EntityType<? extends Hoplite> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 6.5)
                .add(Attributes.ARMOR, 7.0)
                .add(Attributes.FOLLOW_RANGE, 22.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHIELD_UP, false);
        builder.define(WINDING_THROW, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public boolean shieldUp() {
        return entityData.get(SHIELD_UP);
    }

    public boolean windingThrow() {
        return entityData.get(WINDING_THROW);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (throwCooldown > 0) throwCooldown--;
        if (meleeCooldown > 0) meleeCooldown--;

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            entityData.set(SHIELD_UP, false);
            entityData.set(WINDING_THROW, false);
            throwWindup = 0;
            return;
        }

        getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (throwWindup > 0) {
            getNavigation().stop();
            entityData.set(SHIELD_UP, false);
            if (--throwWindup == 0) {
                entityData.set(WINDING_THROW, false);
                if (hasLineOfSight(target)) {
                    performRangedAttack(target, 1.0F);
                }
                throwCooldown = THROW_COOLDOWN;
            }
            return;
        }

        // Only starting and releasing a throw need a fresh sight check.
        double dist = distanceTo(target);
        if (throwCooldown <= 0 && dist >= 4.8 && dist <= 18.0 && hasLineOfSight(target)) {
            throwWindup = THROW_WINDUP;
            entityData.set(WINDING_THROW, true);
            entityData.set(SHIELD_UP, false);
            getNavigation().stop();
            playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.8F, 1.1F);
            return;
        }

        // Phalanx advance: shield locked up while closing or holding melee distance
        entityData.set(SHIELD_UP, dist < 9.0);
        getNavigation().moveTo(target, dist < 4.8 ? 1.08 : 0.92);
        if (dist <= 2.35 && meleeCooldown <= 0) {
            doHurtTarget(target);
            meleeCooldown = 20;
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        ThrownJavelin javelin = new ThrownJavelin(level(), this, 7.0F);
        double dx = target.getX() - getX();
        double dy = target.getY(0.45) - javelin.getY();
        double dz = target.getZ() - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        javelin.shoot(dx, dy + flat * 0.14, dz, 1.55F, 2.0F);
        playSound(SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.1F);
        level().addFreshEntity(javelin);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Vec3 origin = source.getSourcePosition();
        if (origin == null && source.getEntity() != null) {
            origin = source.getEntity().position();
        }
        if (shieldUp() && origin != null && !source.is(DamageTypeTags.BYPASSES_SHIELD)
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot).normalize();
            Vec3 toSource = new Vec3(origin.x - getX(), 0.0, origin.z - getZ());
            if (toSource.lengthSqr() > 1.0E-4 && forward.dot(toSource.normalize()) >= 0.4) {
                playSound(SoundEvents.SHIELD_BLOCK, 0.9F, 1.0F);
                if (source.is(DamageTypeTags.IS_PROJECTILE)) {
                    return false;
                }
                return super.hurt(source, amount * 0.45F);
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }

    public static boolean checkSpawnRules(EntityType<Hoplite> type, ServerLevelAccessor level,
                                          MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && pos.getY() < 56
                && Monster.isDarkEnoughToSpawn(level, pos, random)
                && checkMonsterSpawnRules(type, level, reason, pos, random);
    }
}
